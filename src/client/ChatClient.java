package client;

import common.exception.ChatException;
import common.exception.ConnectionException;
import common.exception.FileNotFoundException;
import common.exception.ProtocolException;
import common.exception.TransferException;
import common.protocol.clientServerMessages.ChatMessage;
import common.protocol.clientServerMessages.DownloadRequest;
import common.protocol.clientServerMessages.LoginRequest;
import common.protocol.clientServerMessages.LogoutRequest;
import common.protocol.clientServerMessages.UploadRequest;
import common.protocol.messageCommon.JsonCodec;
import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.ProtocolIO;
import common.protocol.serverClientMessages.DownloadResponse;
import common.protocol.serverClientMessages.LoginResponse;
import common.protocol.serverClientMessages.UploadResponse;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import common.protocol.messageCommon.ErrorMessage;

/**
 * Cliente do chat: abre os canais de chat e de arquivo, realiza o login,
 * envia mensagens e transfere arquivos. As mensagens assíncronas enviadas
 * pelo servidor (broadcast, lista de usuários, lista de arquivos etc.) são
 * entregues ao listener registrado por {@link #setMessageListener(Consumer)}.
 */
public class ChatClient {

    private static final int BUFFER_SIZE = 16 * 1024;

    private final String HOST;
    
    private final int CHAT_PORT;
    
    private final int FILE_PORT;

    private Socket CHAT_SOCKET;
    
    private BufferedReader chatReader;
    
    private PrintWriter chatWriter;

    private Socket fileSocket;
    
    private InputStream fileIn;
    
    private OutputStream fileOut;

    private String nickname;
    
    private boolean connected;
    
    private boolean loggedIn;

    private volatile boolean listening;
    
    private Thread readerThread;
    
    private Consumer<Message> messageListener;

    private Runnable disconnectListener;

    
    
    public ChatClient (String host, int chatPort, int filePort) {
        
        if (host == null || host.isBlank()) throw new IllegalArgumentException("Host do servidor não pode ser nulo ou vazio.");
        
        if (chatPort <= 0 || chatPort > 65535) throw new IllegalArgumentException("Porta de chat inválida: " + chatPort);
        
        if (filePort <= 0 || filePort > 65535) throw new IllegalArgumentException("Porta de arquivos inválida: " + filePort);
        
        HOST = host;
        
        CHAT_PORT = chatPort;
        
        FILE_PORT = filePort;
    }
        
        

    public String nickname () { return nickname; }

    public boolean isConnected () { return connected; }

    public boolean isLoggedIn () { return loggedIn; }
    
    

    /**
     * Conecta no canal de chat do servidor.
     * O canal de arquivos é aberto no login, após saber o nickname atribuído.
     */
    public void connect () throws IOException {
    
        if (connected) throw new IllegalStateException("Cliente já está conectado.");
        
        CHAT_SOCKET = new Socket(HOST, CHAT_PORT);
        
        chatReader = new BufferedReader(new InputStreamReader(CHAT_SOCKET.getInputStream(), StandardCharsets.UTF_8));
        
        chatWriter = new PrintWriter(new OutputStreamWriter(CHAT_SOCKET.getOutputStream(), StandardCharsets.UTF_8), true);
        
        connected = true;
    }
    
    

    /**
     * Faz login no servidor com o nickname desejado.
     * Retorna o nickname efetivamente atribuído (pode ter sido renomeado pelo servidor).
     */
    public String login (String desiredNickname) throws ChatException, IOException {
    
        requireConnected();
    
        if (loggedIn) throw new ConnectionException("Cliente já está logado no servidor.");
        
        if (desiredNickname == null || desiredNickname.isBlank()) throw new ProtocolException("Nickname desejado não pode ser nulo, vazio ou conter apenas espaços em branco.");

        chatWriter.println(JsonCodec.serialize(new LoginRequest(desiredNickname)));

        String responseLine = chatReader.readLine();
    
        if (responseLine == null) throw new ConnectionException("Servidor fechou a conexão durante o login.");

        Message response = JsonCodec.deserialize(responseLine);

        if (response instanceof ErrorMessage errorMessage) throw new ConnectionException(errorMessage.message());
        
        if (!(response instanceof LoginResponse(boolean accepted, String assignedNickname, String errorMessage))) throw new ProtocolException("Resposta inesperada do servidor durante o login.");
        
        if (!accepted) {
            
            throw new ConnectionException(
            
              errorMessage != null && !errorMessage.isBlank()?

                      errorMessage :
            
                    "Servidor recusou o login sem informar o motivo.");
        }

        nickname = assignedNickname;
        
        connectFileSocket(nickname);
        
        loggedIn = true;
        
        return nickname;
    }

    
    
    /**
     * Registra o ouvinte que receberá as mensagens assíncronas do servidor
     * (broadcast, lista de usuários, lista de arquivos, avisos de sistema etc.).
     */
    public void setMessageListener (Consumer<Message> listener) { messageListener = listener; }



    /**
     * Registra o ouvinte avisado quando o servidor encerra a conexão de conversa. Ele não é chamado
     * quando o próprio cliente fecha a conexão ({@link #logout()} ou {@link #close()}).
     */
    public void setDisconnectListener (Runnable listener) { disconnectListener = listener; }
    
    

    /**
     * Inicia a thread que lê as mensagens do servidor e as entrega ao ouvinte.
     */
    public void startListening () {
        
        requireConnected();
        
        if (listening || (readerThread != null && readerThread.isAlive())) return;
        
        listening = true;
        
        readerThread = new Thread(this::readLoop, "chat-client-reader");
        
        readerThread.setDaemon(true);
        
        readerThread.start();
    }

    
    
    /**
     * Envia uma mensagem de texto para o chat.
     */
    public void sendChatMessage (String text) throws ChatException, IOException {
        
        requireLoggedIn ();
        
        if (text == null || text.isBlank())
            
            throw new ProtocolException("Texto da mensagem não pode ser nulo, vazio ou conter apenas espaços em branco.");
        
        chatWriter.println(JsonCodec.serialize(new ChatMessage(text)));
    }

    
    
    /**
     * Envia um arquivo para o servidor, usando o nome local do arquivo.
     */
    public void uploadFile (Path file) throws ChatException, IOException {
    
        requireLoggedIn();
    
        requireFileSocket();

        if (file == null) throw new ProtocolException("Arquivo não pode ser nulo.");
        
        if (!Files.exists(file)) throw new FileNotFoundException("Arquivo não encontrado no caminho informado: " + file);
        
        if (!Files.isRegularFile(file)) throw new ProtocolException("O caminho informado não é um arquivo comum: " + file);
        
        if (!Files.isReadable(file)) throw new TransferException("O arquivo não pode ser lido (permissão negada): " + file);

        Path fileNamePath = file.getFileName();
        
        if (fileNamePath == null) throw new ProtocolException("O caminho informado não possui um nome de arquivo: " + file);

        String fileName = fileNamePath.toString();
       
        validateUploadFileName(fileName);

       
        long fileSize = Files.size(file);
       
        if (fileSize < 0) throw new TransferException("Não foi possível determinar o tamanho do arquivo: " + file);

        ProtocolIO.writeMessage(fileOut, new UploadRequest(fileName, fileSize));

        try (InputStream fis = Files.newInputStream(file)) {
            
            byte[] buffer = new byte[BUFFER_SIZE];
            
            int read;
            
            while ((read = fis.read(buffer)) != -1) fileOut.write(buffer, 0, read);
            
            fileOut.flush();
        }

        String responseLine = ProtocolIO.readLine(fileIn);
        
        if (responseLine == null) throw new TransferException("Servidor fechou a conexão durante o upload.");

        Message response = JsonCodec.deserialize(responseLine);

        if (response instanceof ErrorMessage errorMessage) throw new TransferException(errorMessage.message());
        
        if (!(response instanceof UploadResponse(boolean accepted, String errorMessage))) throw new ProtocolException("Resposta inesperada do servidor durante o upload.");
        
        if (!accepted) {
        
            throw new TransferException(
        
               errorMessage != null && !errorMessage.isBlank()?

                       errorMessage :
        
                     "Servidor recusou o upload sem informar o motivo.");
        }
    }
    
    

    /**
     * Baixa um arquivo do servidor e o grava em {@code destinationFile}.
     * Se {@code destinationFile} for nulo, grava no diretório atual com o nome remoto.
     */
    public void downloadFile (String remoteFileName, Path destinationFile) throws ChatException, IOException {
        
        requireLoggedIn();
        
        requireFileSocket();

        if (remoteFileName == null || remoteFileName.isBlank())
            
            throw new ProtocolException("Nome do arquivo remoto não pode ser nulo, vazio ou conter apenas espaços em branco.");

        ProtocolIO.writeMessage(fileOut, new DownloadRequest(remoteFileName));

        String responseLine = ProtocolIO.readLine(fileIn);
        
        if (responseLine == null) throw new TransferException("Servidor fechou a conexão durante o download.");

        Message response = JsonCodec.deserialize(responseLine);

        if (response instanceof ErrorMessage errorMessage) throw new TransferException(errorMessage.message());
        
        if (!(response instanceof DownloadResponse(boolean accepted, String fileName, long remaining, String errorMessage)))
            
            throw new ProtocolException("Resposta inesperada do servidor durante o download.");
        
        if (!accepted) {
            
            throw new FileNotFoundException(
                   
              errorMessage != null && !errorMessage.isBlank()?

                      errorMessage :
                   
                   "Arquivo não encontrado no servidor.");
        }

        Path target = destinationFile != null ? destinationFile : Path.of(fileName);

        try (OutputStream fos = Files.newOutputStream(target)) {
        
            byte[] buffer = new byte[BUFFER_SIZE];
        
            while (remaining > 0) {
        
                int read = fileIn.read(buffer, 0, (int) Math.min(buffer.length, remaining));
        
                if (read == -1) throw new TransferException("Conexão encerrada antes de receber todos os bytes do arquivo.");
                
                fos.write(buffer, 0, read);
               
                remaining -= read;
            }
        }
    }

    
    
    /**
     * Envia um logout ao servidor e encerra as duas conexões.
     */
    public void logout () {
    
        if (chatWriter != null && loggedIn) {
    
            try { chatWriter.println(JsonCodec.serialize(new LogoutRequest())); }
            
            catch (RuntimeException ignored) {

                System.out.println("Serialização falhou no método logout. Apenas fechamos os fantoches de meia.");
            }
        }
        
        close();
    }

    
    
    /**
     * Encerra a leitura e fecha os dois canais (chat e arquivos).
     */
    public void close () {
    
        listening = false;
    
        if (readerThread != null) readerThread.interrupt();
    
        closeQuietly(fileIn);
    
        closeQuietly(fileOut);
    
        closeQuietly(fileSocket);
    
        closeQuietly(chatReader);
    
        closeQuietly(chatWriter);
    
        closeQuietly(CHAT_SOCKET);
    
        connected = false;
    
        loggedIn = false;
    }

    
    
    private void readLoop () {
        
        try {
            
            String line;
            
            while (listening && (line = chatReader.readLine()) != null) {
                
                Message message;
                
                try { message = JsonCodec.deserialize(line); }
                
                catch (RuntimeException e) {
                
//                  mensagem malformada: ignora e continua lendo
                
                    continue;
                }
                
                Consumer<Message> listener = messageListener;
                
                if (listener != null) listener.accept(message);
            }
        }
        
        catch (IOException e) {

            System.out.println("Conexão encerrada pelo servidor.");
        }

        finally {

            boolean closedByServer = listening;

            listening = false;

            Runnable listener = disconnectListener;

            if (closedByServer && listener != null) listener.run();
        }
    }

    
    
    private void connectFileSocket (String nickname) throws IOException {
    
        fileSocket = new Socket(HOST, FILE_PORT);
    
        fileIn = new BufferedInputStream(fileSocket.getInputStream());
    
        fileOut = new BufferedOutputStream(fileSocket.getOutputStream());
    
        ProtocolIO.writeMessage(fileOut, new LoginRequest(nickname));
    }
    
    

    private void validateUploadFileName(String fileName) throws ProtocolException {
        
        if (fileName.contains("/"))
            
            throw new ProtocolException("Nome do arquivo não pode conter '/' (barra): isso indicaria um caminho, não um nome de arquivo.");
        
        if (fileName.contains("\\"))
                
            throw new ProtocolException("Nome do arquivo não pode conter '\\' (contra-barra): isso indicaria um caminho, não um nome de arquivo.");
        
        if (fileName.contains(".."))
                
            throw new ProtocolException("Nome do arquivo não pode conter '..' (dois pontos): isso é uma tentativa de path traversal para acessar diretórios acima do permitido.");
    }

    
    
    private void requireConnected () {
        
        if (CHAT_SOCKET == null) throw new IllegalStateException("Cliente nulo. Conecte-se primeiro.");

        if (!connected) throw new IllegalStateException("Cliente não está conectado. Conecte-se primeiro.");
        
        if (CHAT_SOCKET.isClosed()) throw new IllegalStateException("Cliente está fechado. Conecte-se primeiro.");
    }

    
    
    private void requireLoggedIn () {
    
        requireConnected();
    
        if (!loggedIn) throw new IllegalStateException("Cliente não está logado. Chame login() primeiro.");
    }

    
    
    private void requireFileSocket () {
    
        if (fileSocket == null || fileSocket.isClosed() || fileIn == null || fileOut == null)
            
            throw new IllegalStateException("Canal de arquivos não está disponível. Faça login primeiro.");
    }

    
    
    private void closeQuietly (AutoCloseable resource) {
    
        if (resource != null) {
    
            try { resource.close(); }
            
            catch (Exception ignored) {}
        }
    }
}