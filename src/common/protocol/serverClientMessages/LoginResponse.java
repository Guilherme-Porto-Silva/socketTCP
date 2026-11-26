package common.protocol.serverClientMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Resposta ao login. Informa se foi aceito e qual nickname foi efetivamente atribuído
 * (pode ter sido renomeado se já existia um igual).
 *
 * @param accepted Se o login foi aceito
 * @param assignedNickname Nickname efetivamente atribuído (pode diferir do solicitado)
 * @param errorMessage Mensagem de erro, caso o login tenha sido recusado
 */
public record LoginResponse (boolean accepted, String assignedNickname, String errorMessage) implements Message {

    @Override public MessageType getType () { return MessageType.LOGIN_RESPONSE; }
}