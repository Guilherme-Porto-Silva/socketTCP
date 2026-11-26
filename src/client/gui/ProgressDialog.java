package client.gui;

import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.*;

/**
 * Janela que mostra o andamento de um envio ou download: nome do arquivo, barra de progresso com a
 * porcentagem e, abaixo, bytes transferidos, velocidade média e tempo restante. Ela não bloqueia a
 * janela principal (o chat continua funcionando) nem leva o foco do teclado. Quem transfere chama
 * {@link #update(long, long)} de qualquer thread, e a tela se atualiza dez vezes por segundo. Os
 * demais métodos devem rodar na thread de eventos do Swing.
 */
public class ProgressDialog extends JDialog {

    //  a barra usa milésimos para andar de forma suave mesmo em arquivos grandes
    private static final int BAR_SCALE = 1000;

    private final long START_NANOS = System.nanoTime();

    private final JLabel NAME_LABEL = new JLabel();

    private final JProgressBar PROGRESS_BAR = new JProgressBar(0, BAR_SCALE);

//  começa com um espaço para a linha dos detalhes ocupar o lugar dela

    private final JLabel DETAILS_LABEL = new JLabel(" ");

    private final Timer REFRESH_TIMER = new Timer(100, event -> refresh());

    private volatile long transferred;

    private volatile long total = -1;



    /**
     * @param owner Janela dona: o diálogo fica sobre ela e fecha junto com ela
     * @param title Título da janela (por exemplo, "Enviando arquivo")
     * @param fileName Nome do arquivo em transferência
     */
    public ProgressDialog (Frame owner, String title, String fileName) {

        super(owner, title, false);

        NAME_LABEL.setText(fileName);

        NAME_LABEL.setToolTipText(fileName);

        NAME_LABEL.setFont(NAME_LABEL.getFont().deriveFont(Font.BOLD));

//      sem o tamanho total a barra fica indeterminada
        PROGRESS_BAR.setIndeterminate(true);

        PROGRESS_BAR.setStringPainted(true);

        PROGRESS_BAR.setString("Preparando...");

        JPanel content = new JPanel(new GridLayout(0, 1, 0, 8));

        content.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        content.setPreferredSize(new Dimension(440, 120));

        content.add(NAME_LABEL);

        content.add(PROGRESS_BAR);

        content.add(DETAILS_LABEL);

        add(content);

        addWindowListener(new WindowAdapter() {

            @Override public void windowClosed (WindowEvent event) { REFRESH_TIMER.stop(); }
        });

//      sem botão de fechar: a janela some sozinha quando a transferência termina

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        setResizable(false);

        setFocusableWindowState(false);

        pack();

        setLocationRelativeTo(owner);

        REFRESH_TIMER.start();
    }



    /**
     * Informa quantos bytes já foram transferidos e o tamanho total do arquivo. Pode ser chamado de
     * qualquer thread e com a frequência que for: a tela lê esses valores dez vezes por segundo.
     */
    public void update (long transferredBytes, long totalBytes) {

        transferred = transferredBytes;

        total = totalBytes;
    }



    /**
     * Para de atualizar e fecha a janela.
     */
    public void close () {

        REFRESH_TIMER.stop();

        dispose();
    }



    private void refresh () {

        long done = transferred;

        long size = total;

//      ainda sem o tamanho total: a barra continua indeterminada

        if (size < 0) return;

        PROGRESS_BAR.setIndeterminate(false);

        double fraction = size > 0? Math.min(1.0, (double) done / size) : 1.0;

        PROGRESS_BAR.setValue((int) (fraction * BAR_SCALE));

        PROGRESS_BAR.setString((int) (fraction * 100) + "%");

        DETAILS_LABEL.setText(describe(done, size));
    }



//  "2,0 MB de 4,8 MB - 3,4 MB/s - faltam 1 s"

//  a velocidade e o tempo só aparecem depois de 0,8 s

    private String describe (long done, long size) {

        String text = FilesPanel.formatSize(done) + " de " + FilesPanel.formatSize(size);

        long elapsedMillis = (System.nanoTime() - START_NANOS) / 1_000_000;

        if (elapsedMillis < 800 || done <= 0) return text;

        double bytesPerSecond = done * 1000.0 / elapsedMillis;

        text += " - " + FilesPanel.formatSize((long) bytesPerSecond) + "/s";

        if (done < size) text += " - faltam " + formatDuration(Math.round((size - done) / bytesPerSecond));

        return text;
    }



    private String formatDuration (long seconds) {

        if (seconds < 60) return seconds + " s";

        if (seconds < 3600) return (seconds / 60) + " min " + (seconds % 60) + " s";

        return (seconds / 3600) + " h " + ((seconds % 3600) / 60) + " min";
    }
}