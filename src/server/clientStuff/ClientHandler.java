package server.clientStuff;

import common.protocol.clientServerMessages.ChatMessage;
import common.protocol.clientServerMessages.DownloadRequest;
import common.protocol.clientServerMessages.LoginRequest;
import common.protocol.clientServerMessages.LogoutRequest;
import common.protocol.clientServerMessages.UploadRequest;
import common.protocol.messageCommon.ErrorMessage;
import common.protocol.messageCommon.JsonCodec;
import common.protocol.messageCommon.Message;
import common.protocol.serverClientMessages.BroadcastMessage;
import common.protocol.serverClientMessages.FileListMessage;
import common.protocol.serverClientMessages.LoginResponse;
import common.protocol.serverClientMessages.UsersMessage;
import server.fileStuff.FileRegistry;
import server.ServerLogger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Thread responsável por um cliente: lê as mensagens de chat e gerencia o login.
 * Erros são logados e convertidos em ErrorMessage para a GUI do cliente.
 */
public class ClientHandler implements Runnable {

    private final Socket CHAT_SOCKET;

    private final ClientRegistry CLIENT_REGISTRY;

    private final FileRegistry FILE_REGISTRY;

    private final ServerLogger LOGGER;

    private String nickname;

    
    
    public ClientHandler (Socket chatSocket, ClientRegistry clientRegistry, FileRegistry fileRegistry, ServerLogger logger) {
        
        CHAT_SOCKET = chatSocket;
        
        CLIENT_REGISTRY = clientRegistry;
        
        FILE_REGISTRY = fileRegistry;
        
        LOGGER = logger;
    }
    
    

    @Override public void run () {
        
        try (BufferedReader in = new BufferedReader(new InputStreamReader(CHAT_SOCKET.getInputStream(), StandardCharsets.UTF_8));

             PrintWriter out = new PrintWriter(new OutputStreamWriter(CHAT_SOCKET.getOutputStream(), StandardCharsets.UTF_8), true)) {
            
            String line;
            
            while ((line = in.readLine()) != null) {
                
                Message message;
                
                try { message = JsonCodec.deserialize(line); }
                
                catch (Exception e) {
                
                    sendError(out, "ProtocolException", "Mensagem inválida: " + e.getMessage());
                
                    continue;
                }

                if (message instanceof LogoutRequest) {
                   
                    LOGGER.log(nickname + " solicitou logout.");
                   
                    break;
                }

                handleMessage(message, out);
            }
        }
        
        catch (IOException e) { LOGGER.error("Erro de conexão no chat", e); }
        
        finally {
            
            if (nickname != null) {
            
                CLIENT_REGISTRY.remove(nickname);
            
                CLIENT_REGISTRY.broadcast(new BroadcastMessage("Servidor", System.currentTimeMillis(), nickname + " saiu do chat.", true));
            
                CLIENT_REGISTRY.broadcast(new UsersMessage(CLIENT_REGISTRY.getNicknames()));
            }
            
            try { CHAT_SOCKET.close(); }
            
            catch (IOException ignored) {}
        }
    }

    
    
    private void handleMessage (Message message, PrintWriter out) {
    
        switch (message) {
    
            case LoginRequest loginRequest -> handleLogin(loginRequest, out);
    
            case ChatMessage chatMessage -> handleChat(chatMessage, out);
    
            case UploadRequest uploadRequest ->
    
                    sendError(out, "ProtocolException", "Upload deve ser feito pelo socket de arquivos.");
    
            case DownloadRequest downloadRequest ->
    
                    sendError(out, "ProtocolException", "Download deve ser feito pelo socket de arquivos.");
    
            default -> sendError(out, "ProtocolException", "Tipo de mensagem não suportado no canal de chat.");
        }
    }

    
    
    private void handleLogin (LoginRequest request, PrintWriter out) {
        
        if (nickname != null) {
        
            sendError(out, "ConnectionException", "Cliente já está logado.");
        
            return;
        }

        String assigned = CLIENT_REGISTRY.register(CHAT_SOCKET, out, request.nickname());
    
        nickname = assigned;
    
        sendMessage(out, new LoginResponse(true, assigned, null));
    
        CLIENT_REGISTRY.broadcast(new BroadcastMessage("Servidor", System.currentTimeMillis(), assigned + " entrou no chat.", true));
    
        CLIENT_REGISTRY.broadcast(new UsersMessage(CLIENT_REGISTRY.getNicknames()));
    
        sendMessage(out, new FileListMessage(FILE_REGISTRY.getFiles()));
    }

    
    
    private void handleChat (ChatMessage message, PrintWriter out) {
    
        if (nickname == null) {
    
            sendError(out, "ConnectionException", "É necessário fazer login antes de enviar mensagens.");
    
            return;
        }
    
        CLIENT_REGISTRY.broadcast(new BroadcastMessage(nickname, System.currentTimeMillis(), message.text(), false));
    }

    
    
    private void sendMessage (PrintWriter out, Message message) {

        String json = JsonCodec.serialize(message);

        out.println(json);
    }

    private void sendError (PrintWriter out, String code, String message) { sendMessage(out, new ErrorMessage(code, message)); }
}