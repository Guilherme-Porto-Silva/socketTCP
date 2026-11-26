package server.chat;

import server.clientStuff.ClientHandler;
import server.clientStuff.ClientRegistry;
import server.fileStuff.FileRegistry;
import server.ServerLogger;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Fica em loop aceitando conexões de chat e criando uma thread por cliente.
 */
public class ChatAcceptLoop implements Runnable {

    private final ServerSocket SERVER_SOCKET;
    
    private final ClientRegistry CLIENT_REGISTRY;
    
    private final FileRegistry FILE_REGISTRY;
    
    private final ServerLogger LOGGER;

    
    
    public ChatAcceptLoop (ServerSocket serverSocket, ClientRegistry clientRegistry, FileRegistry fileRegistry, ServerLogger logger) {
        
        SERVER_SOCKET = serverSocket;
        
        CLIENT_REGISTRY = clientRegistry;
        
        FILE_REGISTRY = fileRegistry;
        
        LOGGER = logger;
    }

    
    
    @Override public void run () {
    
        while (!SERVER_SOCKET.isClosed()) {
    
            try {
                Socket socket = SERVER_SOCKET.accept();
    
                ClientHandler handler = new ClientHandler(socket, CLIENT_REGISTRY, FILE_REGISTRY, LOGGER);
    
                Thread thread = new Thread(handler, "client-handler");
    
                thread.setDaemon(false);
    
                thread.start();
            }
            
            catch (IOException e) {
            
                if (!SERVER_SOCKET.isClosed()) LOGGER.error("Erro ao aceitar conexão de chat", e);
            }
        }
    }
}