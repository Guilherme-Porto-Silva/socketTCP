package common.protocol.messageCommon;

/**
 * Interface base para todas as mensagens do protocolo.
 * Cada tipo de mensagem é um record que implementa esta interface.
 */
public interface Message {
    /**
     * Retorna o tipo desta mensagem.
     */
    MessageType getType();
}