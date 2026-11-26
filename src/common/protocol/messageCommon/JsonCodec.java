package common.protocol.messageCommon;

import com.google.gson.*;

/**
 * Codec JSON para serialização/desserialização de mensagens do protocolo.
 * Usa Gson para converter entre objetos Message e strings JSON.
 * Cada mensagem é serializada em uma única linha.
 *
 * Dependência: com.google.code.gson:gson:2.10.1
 */
public class JsonCodec {

    private static final Gson GSON = new GsonBuilder().registerTypeAdapter(Message.class, new MessageAdapter()).create();

    /**
     * Serializa uma mensagem para JSON (uma linha).
     */
    public static String serialize (Message message) { return GSON.toJson(message, Message.class); }

    /**
     * Desserializa uma mensagem JSON de volta para o tipo correto.
     */
    public static Message deserialize (String json) { return GSON.fromJson(json, Message.class); }
}