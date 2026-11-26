package common.protocol.clientServerMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Mensagem de chat enviada pelo cliente.
 *
 * @param text Texto da mensagem
 */
public record ChatMessage(String text) implements Message {

    public ChatMessage {

        if (text == null || text.isBlank())

            throw new IllegalArgumentException("Texto da mensagem não pode ser vazio");
    }

    @Override public MessageType getType () { return MessageType.MSG; }
}