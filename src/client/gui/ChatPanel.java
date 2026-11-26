package client.gui;

import common.protocol.serverClientMessages.BroadcastMessage;
import java.awt.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Painel do chat: histórico de mensagens com um estilo para cada tipo (mensagem própria, mensagem
 * de outro usuário, aviso do sistema e erro) e a linha para digitar e enviar. O painel cuida só da
 * tela: o texto digitado vai para o listener registrado em {@link #setSendListener(Consumer)} e as
 * mensagens entram pelos métodos {@code show}. Todos os métodos devem rodar na thread de eventos
 * do Swing.
 */
public class ChatPanel extends JPanel {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

//  folga, em pixels, para considerar o histórico rolado até o fim

    private static final int END_MARGIN = 8;

    private static final AttributeSet TEXT_STYLE = new SimpleAttributeSet();

    private static final AttributeSet TIME_STYLE = newStyle(Color.GRAY, false, false);

    private static final AttributeSet OWN_STYLE = newStyle(new Color(25, 100, 190), true, false);

    private static final AttributeSet OTHER_STYLE = newStyle(new Color(30, 125, 65), true, false);

    private static final AttributeSet SYSTEM_STYLE = newStyle(Color.GRAY, false, true);

    private static final AttributeSet ERROR_STYLE = newStyle(new Color(190, 40, 40), false, true);

    private final JTextPane CHAT_LOG = new JTextPane();

    private final JScrollPane CHAT_SCROLL = new JScrollPane(CHAT_LOG);

    private final JTextField CHAT_INPUT = new JTextField();

    private final JButton SEND_BUTTON = new JButton("Enviar");

    private Consumer<String> sendListener;



    public ChatPanel () {

        super(new BorderLayout(0, 6));

        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder("Chat"), BorderFactory.createEmptyBorder(2, 6, 6, 6)));

        CHAT_LOG.setEditable(false);

//      o caret fica parado: quem decide quando rolar até o fim é o appendLine

        if (CHAT_LOG.getCaret() instanceof DefaultCaret caret) caret.setUpdatePolicy(DefaultCaret.NEVER_UPDATE);

        CHAT_INPUT.addActionListener(event -> submit());

        SEND_BUTTON.addActionListener(event -> submit());

        JPanel inputRow = new JPanel(new BorderLayout(6, 0));

        inputRow.add(CHAT_INPUT, BorderLayout.CENTER);

        inputRow.add(SEND_BUTTON, BorderLayout.EAST);

        add(CHAT_SCROLL, BorderLayout.CENTER);

        add(inputRow, BorderLayout.SOUTH);
    }



    /**
     * Registra quem recebe o texto digitado. O texto chega sem espaços nas pontas e nunca vazio;
     * depois que o listener retorna, o painel limpa a linha de digitação.
     */
    public void setSendListener (Consumer<String> listener) { sendListener = listener; }



    /**
     * Habilita ou desabilita a linha de envio. O histórico continua visível nos dois casos.
     */
    public void setChatEnabled (boolean enabled) {

        CHAT_INPUT.setEnabled(enabled);

        SEND_BUTTON.setEnabled(enabled);
    }



    /**
     * Leva o foco do teclado para a linha de digitação.
     */
    public void focusInput () { CHAT_INPUT.requestFocusInWindow(); }



    /**
     * Mostra uma mensagem recebida do servidor. Avisos do sistema aparecem em itálico e, entre as
     * mensagens de usuários, as de {@code ownNickname} ganham outra cor e levam o histórico até o fim.
     */
    public void showBroadcast (BroadcastMessage broadcast, String ownNickname) {

        if (broadcast.systemMessage()) {

            appendLine(broadcast.timestamp(), "", TEXT_STYLE, broadcast.text(), SYSTEM_STYLE, false);

            return;
        }

        boolean own = broadcast.sender().equals(ownNickname);

        appendLine(broadcast.timestamp(), broadcast.sender() + ": ", own? OWN_STYLE : OTHER_STYLE, broadcast.text(), TEXT_STYLE, own);
    }



    /**
     * Mostra um aviso local (por exemplo, "Você saiu do chat.") com o horário atual.
     */
    public void showNotice (String text) { appendLine(System.currentTimeMillis(), "", TEXT_STYLE, text, SYSTEM_STYLE, false); }



    /**
     * Mostra uma mensagem de erro com o horário atual.
     */
    public void showError (String text) { appendLine(System.currentTimeMillis(), "", TEXT_STYLE, text, ERROR_STYLE, false); }



    private void submit () {

        String text = CHAT_INPUT.getText().trim();

        if (text.isEmpty() || sendListener == null) return;

        sendListener.accept(text);

        CHAT_INPUT.setText("");
    }



    private void appendLine (long timestamp, String sender, AttributeSet senderStyle, String text, AttributeSet textStyle, boolean forceScroll) {

//      mede antes de inserir: depois da inserção a barra já cresceu e o "estar no fim" some

        boolean followEnd = forceScroll || isAtEnd();

        append("[" + formatTime(timestamp) + "] ", TIME_STYLE);

        append(sender, senderStyle);

        append(text + "\n", textStyle);

        if (followEnd) scrollToEnd();
    }



    private void append (String text, AttributeSet style) {

        StyledDocument document = CHAT_LOG.getStyledDocument();

        try { document.insertString(document.getLength(), text, style); }

        catch (BadLocationException e) { throw new IllegalStateException("Posição inválida no histórico do chat.", e); }
    }



    private boolean isAtEnd () {

        JScrollBar bar = CHAT_SCROLL.getVerticalScrollBar();

        return bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - END_MARGIN;
    }



    //  adiado com invokeLater para rolar depois que o Swing recalcula o tamanho do histórico

    private void scrollToEnd () {

        SwingUtilities.invokeLater(() -> {

            JScrollBar bar = CHAT_SCROLL.getVerticalScrollBar();

            bar.setValue(bar.getMaximum());
        });
    }



    private String formatTime (long timestamp) {

        return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault()).format(TIME_FORMATTER);
    }



    private static AttributeSet newStyle (Color color, boolean bold, boolean italic) {

        SimpleAttributeSet style = new SimpleAttributeSet();

        StyleConstants.setForeground(style, color);

        StyleConstants.setBold(style, bold);

        StyleConstants.setItalic(style, italic);

        return style;
    }
}