package common.protocol.serverClientMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Resposta à requisição de download. Informa se o arquivo existe e será enviado.
 * Os bytes serão enviados pelo servidor pelo socket de arquivos.
 *
 * @param accepted Se o arquivo existe e será enviado
 * @param fileName Nome do arquivo
 * @param fileSize Tamanho do arquivo em bytes (0 se não aceito)
 * @param errorMessage Mensagem de erro, caso o arquivo não exista
 */
public record DownloadResponse (boolean accepted, String fileName, long fileSize, String errorMessage) implements Message {

    @Override public MessageType getType () { return MessageType.DOWNLOAD_RESPONSE; }
}