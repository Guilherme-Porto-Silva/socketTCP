package server.fileStuff;

import common.exception.ChatException;
import common.exception.TransferException;
import common.model.FileInfo;
import common.protocol.clientServerMessages.DownloadRequest;
import common.protocol.clientServerMessages.LoginRequest;
import common.protocol.clientServerMessages.UploadRequest;
import common.protocol.messageCommon.JsonCodec;
import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.ProtocolIO;
import common.protocol.serverClientMessages.DownloadResponse;
import common.protocol.serverClientMessages.FileListMessage;
import common.protocol.serverClientMessages.NewFileMessage;
import common.protocol.serverClientMessages.UploadResponse;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import common.protocol.messageCommon.ErrorMessage;
import server.ServerConfig;
import server.ServerLogger;
import server.clientStuff.ClientRegistry;

/**
 * Thread responsável pelo canal de arquivos de um cliente.
 * Realiza o handshake, uploads e downloads. Só registra o arquivo no FileRegistry
 * depois que a transferência for concluída com sucesso.
 */
public class FileHandler implements Runnable {

    private final Socket FILE_SOCKET;

    private final ClientRegistry CLIENT_REGISTRY;

    private final FileRegistry FILE_REGISTRY;

    private final ServerLogger LOGGER;

    private final ServerConfig CONFIGURATION;

    private String nickname;

    private InputStream in;

    private OutputStream out;



    public FileHandler(Socket fileSocket, ClientRegistry clientRegistry, FileRegistry fileRegistry, ServerLogger logger, ServerConfig config) {

        FILE_SOCKET = fileSocket;

        CLIENT_REGISTRY = clientRegistry;

        FILE_REGISTRY = fileRegistry;

        LOGGER = logger;

        CONFIGURATION = config;
    }



    @Override public void run () {

        try {

            in = new BufferedInputStream(FILE_SOCKET.getInputStream());

            out = new BufferedOutputStream(FILE_SOCKET.getOutputStream());

            if (!doHandshake()) return;

            while (true) {

                String requestLine = ProtocolIO.readLine(in);

                if (requestLine == null) break;

                Message request;

                try { request = JsonCodec.deserialize(requestLine); }

                catch (Exception e) {

                    sendError("ProtocolException", "Mensagem inválida no canal de arquivos: " + e.getMessage());

                    continue;
                }

                if (request instanceof UploadRequest upload) processUpload(upload);

                else if (request instanceof DownloadRequest download) processDownload(download);

                else sendError("ProtocolException", "Tipo de mensagem inválido no canal de arquivos.");
            }
        }

        catch (IOException e) { LOGGER.error("Erro no socket de arquivos", e); }

        finally {

            try { FILE_SOCKET.close(); }

            catch (IOException ignored) {}
        }
    }



    private boolean doHandshake() {

        try {

            String handshakeLine = ProtocolIO.readLine(in);

            if (handshakeLine == null) {

                LOGGER.log("Socket de arquivo fechado antes do handshake.");

                return false;
            }

            Message handshake;

            try { handshake = JsonCodec.deserialize(handshakeLine); }

            catch (Exception e) {

                sendError("ProtocolException", "Handshake inválido: " + e.getMessage());

                return false;
            }

            if (!(handshake instanceof LoginRequest login)) {

                sendError("ProtocolException", "Handshake deve conter um nickname.");

                return false;
            }

            nickname = login.nickname();

            boolean attached = CLIENT_REGISTRY.attachFileSocket(nickname, FILE_SOCKET);

            if (!attached) {

                sendError("ConnectionException", "Cliente não está logado no chat: " + nickname);

                return false;
            }

            LOGGER.log("Socket de arquivo associado a: " + nickname);

            return true;
        }

        catch (IOException e) {

            LOGGER.error("Erro no handshake do socket de arquivos", e);

            return false;
        }
    }



    private void processUpload (UploadRequest upload) {

        String uniqueName = null;

        Path target = null;

        boolean complete = false;

        try {
            uniqueName = FILE_REGISTRY.generateUniqueFileName(upload.fileName());

            target = FILE_REGISTRY.resolve(uniqueName);

            try (FileOutputStream fos = new FileOutputStream(target.toFile())) {

                long remaining = upload.fileSize();

                byte[] buffer = new byte[CONFIGURATION.bufferSize()];

                while (remaining > 0) {

                    int read = in.read(buffer, 0, (int) Math.min(buffer.length, remaining));

                    if (read == -1) throw new TransferException("Conexão encerrada durante o upload.");

                    fos.write(buffer, 0, read);

                    remaining -= read;
                }
            }

            complete = true;
        }

        catch (ChatException e) {

            if (uniqueName != null) FILE_REGISTRY.releaseReservation(uniqueName);

            cleanupPartialFile(target);

            sendError(e.getClass().getSimpleName(), e.getMessage());
        }

        catch (IOException e) {

            if (uniqueName != null) FILE_REGISTRY.releaseReservation(uniqueName);

            cleanupPartialFile(target);

            sendError("TransferException", "Erro de I/O no upload: " + e.getMessage());

            LOGGER.error("Erro de I/O no upload", e);
        }

        if (!complete) return;

        FileInfo file = new FileInfo(uniqueName, upload.fileSize(), nickname, System.currentTimeMillis());

        FILE_REGISTRY.addFile(file);

        sendResponse(new UploadResponse(true, null));

        CLIENT_REGISTRY.broadcast(new NewFileMessage(uniqueName, upload.fileSize(), nickname));

        CLIENT_REGISTRY.broadcast(new FileListMessage(FILE_REGISTRY.getFiles()));
    }



    private void processDownload(DownloadRequest download) {

        try {

            FileInfo file = FILE_REGISTRY.getFile(download.fileName());

            if (file == null) {

                sendResponse(new DownloadResponse(false, download.fileName(), 0, "Arquivo não encontrado."));

                return;
            }

            Path path = FILE_REGISTRY.resolve(file.name());

            sendResponse(new DownloadResponse(true, file.name(), file.fileSize(), null));

            try (InputStream fis = new FileInputStream(path.toFile())) {

                byte[] buffer = new byte[CONFIGURATION.bufferSize()];

                int read;

                while ((read = fis.read(buffer)) != -1) out.write(buffer, 0, read);

                out.flush();
            }
        }

        catch (IOException e) {

            sendError("TransferException", "Erro de I/O no download: " + e.getMessage());

            LOGGER.error("Erro de I/O no download", e);
        }
    }



    private void cleanupPartialFile(Path path) {

        if (path != null) {

            try { Files.deleteIfExists(path); }

            catch (IOException ignored) {}
        }
    }



    private void sendResponse(Message message) {

        try { ProtocolIO.writeMessage(out, message); }

        catch (IOException e) { LOGGER.error("Falha ao enviar resposta no canal de arquivos", e); }
    }



    private void sendError(String code, String message) {

        try { ProtocolIO.writeMessage(out, new ErrorMessage(code, message)); }

        catch (IOException e) { LOGGER.error("Falha ao enviar ErrorMessage no canal de arquivos", e); }
    }
}