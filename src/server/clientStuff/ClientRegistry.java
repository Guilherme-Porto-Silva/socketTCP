package server.clientStuff;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import common.protocol.messageCommon.JsonCodec;
import common.protocol.messageCommon.Message;
import server.ServerLogger;

/**
 * Mantém o "banco em memória" de clientes conectados.
 * Atualiza a lista de usuários apenas depois de confirmar que o login foi aceito.
 */
public class ClientRegistry {

    private final ConcurrentHashMap<String, ConnectedClient> CLIENTES;

    private final ConcurrentHashMap<String, Integer> NICKNAMES;

    private final ServerLogger LOGGER;



    public int count () { return CLIENTES.size(); }

    public List<String> getNicknames () { return List.copyOf(CLIENTES.keySet()); }

    public ConnectedClient get (String nickname) { return CLIENTES.get(nickname); }



    public ClientRegistry (ServerLogger logger) {

        LOGGER = logger;

        NICKNAMES = new ConcurrentHashMap<>();

        CLIENTES = new ConcurrentHashMap<>();
    }



    /**
     * Registra um novo cliente, renomeando se o nickname já existir.
     * O nome atribuído fica no formato "nickname - cadastro N" a partir do segundo cadastro.
     */
    public synchronized String register (Socket chatSocket, PrintWriter chatWriter, String desiredNickname) {

        String assigned = desiredNickname;

        if (CLIENTES.containsKey(desiredNickname)) {

            int count = NICKNAMES.compute(desiredNickname, (key, value) -> value == null ? 2 : value + 1);

            assigned = desiredNickname + " - cadastro " + count;
        }

        ConnectedClient client = new ConnectedClient(assigned, chatSocket, chatWriter);

        CLIENTES.put(assigned, client);

        LOGGER.log("Cliente registrado: " + assigned);

        return assigned;
    }



    public boolean attachFileSocket(String nickname, Socket fileSocket) throws IOException {

        ConnectedClient client = CLIENTES.get(nickname);

        if (client == null) return false;

        client.attachFileSocket(fileSocket);

        return true;
    }



    public void remove(String nickname) {

        ConnectedClient client = CLIENTES.remove(nickname);

        if (client != null) {

            client.close();

            LOGGER.log("Cliente removido: " + nickname);
        }
    }



    public void broadcast (Message message) {

        String json = JsonCodec.serialize(message);

        for (ConnectedClient client : CLIENTES.values()) client.sendChatLine(json);
    }
}