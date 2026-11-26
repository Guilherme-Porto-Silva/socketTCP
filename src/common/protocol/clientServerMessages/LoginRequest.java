package common.protocol.clientServerMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Requisição de login. Enviada pelo cliente ao conectar.
 *
 * @param nickname Nickname desejado pelo cliente
 */
public record LoginRequest(String nickname) implements Message {

    public LoginRequest {

        if (nickname == null || nickname.isBlank())

            throw new IllegalArgumentException("Nickname não pode ser vazio");
    }

    @Override public MessageType getType () { return MessageType.LOGIN; }
}