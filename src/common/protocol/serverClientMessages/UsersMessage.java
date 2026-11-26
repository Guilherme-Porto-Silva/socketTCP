package common.protocol.serverClientMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

import java.util.List;

/**
 * Lista atualizada de usuários conectados. Enviada pelo servidor a todos
 * sempre que alguém entra ou sai.
 *
 * @param nicknames Lista de nicknames dos usuários conectados
 */
public record UsersMessage (List<String> nicknames) implements Message {

    public UsersMessage {

        if (nicknames == null) throw new IllegalArgumentException("Lista de nicknames não pode ser nula");

        nicknames = List.copyOf(nicknames); // lista imutável
    }

    @Override public MessageType getType () { return MessageType.USERS; }
}