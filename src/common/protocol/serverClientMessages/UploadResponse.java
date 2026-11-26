package common.protocol.serverClientMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Resposta à requisição de upload. Informa se o servidor está pronto
 * para receber os bytes do arquivo.
 *
 * @param accepted Se o servidor aceitou o upload
 * @param errorMessage Mensagem de erro, caso tenha sido recusado
 */
public record UploadResponse (boolean accepted, String errorMessage) implements Message {

    @Override public MessageType getType () { return MessageType.UPLOAD_RESPONSE; }
}