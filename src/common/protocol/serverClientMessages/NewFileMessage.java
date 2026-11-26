package common.protocol.serverClientMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Aviso de novo arquivo disponível no servidor. Enviado pelo servidor
 * a todos os clientes após um upload bem-sucedido.
 *
 * @param fileName Nome do arquivo
 * @param fileSize Tamanho em bytes
 * @param authorNickname Nickname do autor
 */
public record NewFileMessage (String fileName, long fileSize, String authorNickname) implements Message {

    @Override public MessageType getType () { return MessageType.NEW_FILE; }
}