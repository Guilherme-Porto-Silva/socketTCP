package common.model;

/**
 * Representa um usuário conectado ao chat.
 * Armazena as informações de identificação de um participante.
 */
public record UserInfo (String nickname) {

    public UserInfo {

        if (nickname == null || nickname.isBlank())

            throw new IllegalArgumentException("Nickname veio vazio. Precisamos saber como chamar cada usuário.");
    }
}