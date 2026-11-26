package client.gui;

import java.awt.*;
import javax.swing.*;

/**
 * Barra de estado da janela principal: uma linha de texto com a situação atual (desconectado,
 * conectando, conectado, transferindo...) e, à direita, uma barra animada que indica que o
 * programa está ocupado. Todos os métodos devem rodar na thread de eventos do Swing.
 */
public class StatusBar extends JPanel {

//  começa com um espaço para a linha do texto ocupar o lugar dela mesmo sem mensagem

    private final JLabel STATUS_LABEL = new JLabel(" ");

    private final JProgressBar BUSY_BAR = new JProgressBar();



    public StatusBar () {

        super(new BorderLayout(8, 0));

        setBorder(BorderFactory.createCompoundBorder(

          BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY),

          BorderFactory.createEmptyBorder(5, 10, 5, 10))
        );

        BUSY_BAR.setIndeterminate(true);

        BUSY_BAR.setVisible(false);

        BUSY_BAR.setPreferredSize(new Dimension(160, 14));

        add(STATUS_LABEL, BorderLayout.CENTER);

        add(BUSY_BAR, BorderLayout.EAST);
    }



    /**
     * Mostra o texto da situação atual. O texto também vai para a dica de ferramenta, para o caso
     * de a janela ficar estreita e cortar o fim da linha. Um texto vazio limpa a linha.
     */
    public void setStatus (String text) {

        boolean blank = text == null || text.isBlank();

        STATUS_LABEL.setText(blank? " " : text);

        STATUS_LABEL.setToolTipText(blank? null : text);
    }



    /**
     * Mostra ou esconde a barra animada de "ocupado" (por exemplo, enquanto conecta).
     */
    public void setBusy (boolean busy) { BUSY_BAR.setVisible(busy); }
}