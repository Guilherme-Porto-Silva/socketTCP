package client.gui;

/**
* Dados confirmados na janela de conexão.
*
* @param host Endereço do servidor, sem espaços nas pontas
* @param chatPort Porta do canal de chat (de 1 a 65535)
* @param filePort Porta do canal de arquivos (de 1 a 65535)
* @param nickname Apelido desejado, sem espaços nas pontas
*/
public record ConnectionData (String host, int chatPort, int filePort, String nickname) {}