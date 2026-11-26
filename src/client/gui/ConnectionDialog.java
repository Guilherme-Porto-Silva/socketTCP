package client.gui;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.*;

/**
 * Janela modal que pede os dados da conexão: endereço do servidor, portas do chat e dos arquivos
 * e apelido. Os dados são conferidos aqui mesmo, e o problema aparece dentro da janela, que só
 * fecha com dados válidos ou quando o usuário cancela. Deve ser usada na thread de eventos do Swing.
 */
public class ConnectionDialog extends JDialog {

    private static final Color ERROR_COLOR = new Color(190, 40, 40);

    private final JTextField HOST_FIELD = new JTextField(18);

    private final JTextField CHAT_PORT_FIELD = new JTextField(18);

    private final JTextField FILE_PORT_FIELD = new JTextField(18);

    private final JTextField NICKNAME_FIELD = new JTextField(18);

//  começa com um espaço para a linha do erro ocupar o lugar dela e a janela manter o tamanho

    private final JLabel ERROR_LABEL = new JLabel(" ");

    private final JButton CONNECT_BUTTON = new JButton("Conectar");

    private final JButton CANCEL_BUTTON = new JButton("Cancelar");

    private ConnectionData result;



    /**
     * @param owner Janela dona, usada para centralizar este diálogo
     * @param initial Dados que já aparecem preenchidos (por exemplo, os da última conexão)
     */
    public ConnectionDialog (Frame owner, ConnectionData initial) {

        super(owner, "Conectar ao servidor", true);

        if (initial == null) throw new IllegalArgumentException("Informe os dados iniciais da conexão.");

        HOST_FIELD.setText(initial.host());

        CHAT_PORT_FIELD.setText(String.valueOf(initial.chatPort()));

        FILE_PORT_FIELD.setText(String.valueOf(initial.filePort()));

        NICKNAME_FIELD.setText(initial.nickname());

        ERROR_LABEL.setForeground(ERROR_COLOR);

        CONNECT_BUTTON.addActionListener(event -> confirm());

        CANCEL_BUTTON.addActionListener(event -> dispose());

        getRootPane().setDefaultButton(CONNECT_BUTTON);

        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        addWindowListener(new WindowAdapter() {



//      Como o apelido é o que o usuário mais troca, o foco já começa nele e com o texto selecionado

    @Override public void windowOpened (WindowEvent event) {

           NICKNAME_FIELD.requestFocusInWindow();

            NICKNAME_FIELD.selectAll();
        }
    });

        add(buildContent());

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        setResizable(false);

        pack();

        setLocationRelativeTo(owner);
    }



    /**
     * Mostra a janela e espera o usuário decidir. Devolve os dados confirmados ou null quando ele
     * cancela (botão Cancelar, tecla Esc ou fechar a janela).
     */
    public ConnectionData showDialog () {

        result = null;

        setVisible(true);

        return result;
    }



    private JPanel buildContent () {

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));

        form.add(new JLabel("Servidor:"));

        form.add(HOST_FIELD);

        form.add(new JLabel("Porta do chat:"));

        form.add(CHAT_PORT_FIELD);

        form.add(new JLabel("Porta de arquivos:"));

        form.add(FILE_PORT_FIELD);

        form.add(new JLabel("Apelido:"));

        form.add(NICKNAME_FIELD);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));

        buttons.add(CONNECT_BUTTON);

        buttons.add(CANCEL_BUTTON);

        JPanel footer = new JPanel(new BorderLayout(0, 6));

        footer.add(ERROR_LABEL, BorderLayout.NORTH);

        footer.add(buttons, BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout(0, 10));

        content.setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));

        content.add(form, BorderLayout.CENTER);

        content.add(footer, BorderLayout.SOUTH);

        return content;
    }



    private void confirm () {

        ERROR_LABEL.setText(" ");

        ConnectionData data = readData();

        if (data == null) return;

        result = data;

        dispose();
    }



    private ConnectionData readData () {

        String host = HOST_FIELD.getText().trim();

        if (host.isEmpty()) return reject(HOST_FIELD, "Informe o endereço do servidor.");

        if (host.matches(".*\\s.*")) return reject(HOST_FIELD, "Informe o endereço do servidor sem espaços.");

        int chatPort = parsePort(CHAT_PORT_FIELD.getText());

        if (chatPort < 0) return reject(CHAT_PORT_FIELD, "Informe a porta do chat (de 1 a 65535).");

        int filePort = parsePort(FILE_PORT_FIELD.getText());

        if (filePort < 0) return reject(FILE_PORT_FIELD, "Informe a porta de arquivos (de 1 a 65535).");

        String nickname = NICKNAME_FIELD.getText().trim();

        if (nickname.isEmpty()) return reject(NICKNAME_FIELD, "Informe o seu apelido.");

        return new ConnectionData(host, chatPort, filePort, nickname);
    }



//  devolve -1 quando o texto não é uma porta válida

    private int parsePort (String text) {

        try {

            int port = Integer.parseInt(text.trim());

            if (port >= 1 && port <= 65535) return port;
        }

        catch (NumberFormatException ignored) {}

        return -1;
    }



//  mostra o problema, leva o foco para o campo com defeito e devolve null para o "return reject(...)"

    private ConnectionData reject (JTextField field, String message) {

        ERROR_LABEL.setText(message);

        field.requestFocusInWindow();

        field.selectAll();

        return null;
    }
}