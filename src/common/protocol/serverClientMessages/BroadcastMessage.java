package common.protocol.serverClientMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Mensagem broadcast enviada pelo servidor para todos os clientes.
 * Pode ser uma mensagem de chat ou um aviso de sistema.
 *
 * @param sender Nickname do remetente (ou "Sistema" para avisos)
 * @param timestamp Timestamp da mensagem em millis
 * @param text Texto da mensagem
 * @param systemMessage True se for aviso de sistema (entrada, saída, novo arquivo)
 */
public record BroadcastMessage (String sender, long timestamp, String text, boolean systemMessage) implements Message {

    @Override public MessageType getType () { return MessageType.BROADCAST; }
}