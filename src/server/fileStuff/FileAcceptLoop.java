package server.fileStuff;

import server.ServerConfig;
import server.ServerLogger;
import server.clientStuff.ClientRegistry;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Fica em loop aceitando conexões de arquivo e criando uma thread por canal.
 */
public class FileAcceptLoop implements Runnable {

    private final ServerSocket SERVER_SOCKET;
    
    private final ClientRegistry CLIENT_REGISTRY;
    
    private final FileRegistry FILE_REGISTRY;
    
    private final ServerLogger LOGGER;
    
    private final ServerConfig CONFIGURATION;

    
    
    public FileAcceptLoop(ServerSocket serverSocket, ClientRegistry clientRegistry, FileRegistry fileRegistry, ServerLogger logger, ServerConfig config) {
    
        SERVER_SOCKET = serverSocket;
    
        CLIENT_REGISTRY = clientRegistry;
    
        FILE_REGISTRY = fileRegistry;
    
        LOGGER = logger;
    
        CONFIGURATION = config;
    }

    
    
    @Override public void run () {
        
        while (!SERVER_SOCKET.isClosed()) {
        
            try {
                Socket socket = SERVER_SOCKET.accept();
        
                FileHandler handler = new FileHandler(socket, CLIENT_REGISTRY, FILE_REGISTRY, LOGGER, CONFIGURATION);
        
                Thread thread = new Thread(handler, "file-handler");
        
                thread.setDaemon(false);
        
                thread.start();
            }
            
            catch (IOException e) {
            
                if (!SERVER_SOCKET.isClosed()) LOGGER.error("Erro ao aceitar conexão de arquivo", e);
            }
        }
    }
}