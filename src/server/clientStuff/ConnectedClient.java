package server.clientStuff;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.Socket;
import common.protocol.messageCommon.JsonCodec;
import common.protocol.messageCommon.Message;

/**
 * Representa um cliente conectado: socket de chat e socket de arquivos.
 * O socket de arquivos é associado depois do login, via handshake.
 */
public class ConnectedClient {

    private final String NICKNAME;

    private final Socket CHAT_SOCKET;

    private final PrintWriter CHAT_WRITTER;

    private volatile Socket fileSocket;

    private volatile OutputStream fileOutputStream;



    public ConnectedClient (String nickname, Socket chatSocket, PrintWriter chatWriter) {

        NICKNAME = nickname;

        CHAT_SOCKET = chatSocket;

        CHAT_WRITTER = chatWriter;
    }



    public String nickname () { return NICKNAME; }

    public Socket chatSocket () { return CHAT_SOCKET; }

    public Socket fileSocket () { return fileSocket; }

    public OutputStream fileOutputStream () { return fileOutputStream; }

    
    
    public void attachFileSocket (Socket socket) throws IOException {
    
        fileSocket = socket;
    
        fileOutputStream = new BufferedOutputStream(socket.getOutputStream());
    }

    
    
    public void sendChatMessage (Message message) {
    
        String json = JsonCodec.serialize(message);
    
        CHAT_WRITTER.println(json);
    }

    public void sendChatLine (String json) { CHAT_WRITTER.println(json); }

    
    
    public void close () {
    
        try { CHAT_SOCKET.close(); }
        
        catch (IOException ignored) {}
        
        if (fileSocket != null) {
            
            try { fileSocket.close(); }
            
            catch (IOException ignored) {}
        }
    }
}