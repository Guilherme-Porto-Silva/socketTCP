package server.chat;

import server.*;
import server.clientStuff.ClientRegistry;
import server.fileStuff.FileAcceptLoop;
import server.fileStuff.FileRegistry;

import java.net.ServerSocket;

/**
 * Classe principal do servidor. Abre os sockets de chat e arquivo,
 * e inicia as threads de aceitação.
 */
public class ChatServer {

    public static void main (String[] args) {

        try {

            ServerConfig config = ServerConfig.defaultConfig();

            ServerLogger logger = new ServerLogger(config.logFile());

            ClientRegistry clientRegistry = new ClientRegistry(logger);

            FileRegistry fileRegistry = new FileRegistry(config.filesDirectory(), logger);

            try (ServerSocket chatServerSocket = new ServerSocket(config.chatPort());

                 ServerSocket fileServerSocket = new ServerSocket(config.filePort())) {

                logger.log("Servidor iniciado. Chat na porta " + config.chatPort() + ", arquivos na porta " + config.filePort());

                ChatAcceptLoop chatLoop = new ChatAcceptLoop(chatServerSocket, clientRegistry, fileRegistry, logger);

                FileAcceptLoop fileLoop = new FileAcceptLoop(fileServerSocket, clientRegistry, fileRegistry, logger, config);

                Thread chatThread = new Thread(chatLoop, "chat-accept-loop");

                Thread fileThread = new Thread(fileLoop, "file-accept-loop");

                chatThread.start();

                fileThread.start();

                chatThread.join();

                fileThread.join();
            }
        }

        catch (Exception e) {

            System.err.println("Falha ao iniciar o servidor: " + e.getMessage());

            e.printStackTrace();
        }
    }
}