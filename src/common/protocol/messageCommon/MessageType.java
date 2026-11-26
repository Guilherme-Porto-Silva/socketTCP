package common.protocol.messageCommon;

/**
 * Enumera todos os tipos de mensagem do protocolo.
 * Usado para identificar o tipo ao serializar/desserializar JSON.
 */
public enum MessageType {

//     Cliente → Servidor

    LOGIN,

    MSG,

    UPLOAD_REQUEST,

    DOWNLOAD_REQUEST,

    LOGOUT,

//     Servidor → Cliente

    LOGIN_RESPONSE,

    BROADCAST,

    USERS,

    UPLOAD_RESPONSE,

    NEW_FILE,

    FILE_LIST,

    DOWNLOAD_RESPONSE,

//     Ambos

    ERROR
}