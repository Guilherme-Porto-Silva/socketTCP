package common.protocol.clientServerMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Requisição de logout. Enviada pelo cliente ao desconectar voluntariamente.
 */
public record LogoutRequest () implements Message {

    @Override public MessageType getType () { return MessageType.LOGOUT; }
}