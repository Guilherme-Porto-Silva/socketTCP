package client.gui;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.Border;

/**
 * Painel dos usuários online: lista em ordem alfabética, com a quantidade no título. O usuário desta
 * janela aparece em negrito e com "(você)" depois do apelido. O painel cuida só da tela: a lista
 * chega por {@link #setUsers(List, String)}. Todos os métodos devem rodar na thread de eventos do
 * Swing.
 */
public class UsersPanel extends JPanel {

    private final DefaultListModel<String> USERS_MODEL = new DefaultListModel<>();

    private final JList<String> USERS_LIST = new JList<>(USERS_MODEL);

    private String windowNickname;



    public UsersPanel () {

        super(new BorderLayout());

        setBorder(titledBorder("Usuários online"));

        setPreferredSize(new Dimension(220, 0));

        DefaultListCellRenderer renderer = new DefaultListCellRenderer() {

            @Override public Component getListCellRendererComponent (JList<?> list, Object value, int index, boolean selected, boolean focused) {

                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);

                boolean own = value.equals(windowNickname);

                label.setText(own? value + " (você)" : String.valueOf(value));

                label.setFont(label.getFont().deriveFont(own? Font.BOLD : Font.PLAIN));

                return label;
            }
        };

//      os apelidos vêm de outros usuários: um texto que comece com <html> aparece como texto, e não como página
        
        renderer.putClientProperty("html.disable", Boolean.TRUE);

        USERS_LIST.setCellRenderer(renderer);

        add(new JScrollPane(USERS_LIST), BorderLayout.CENTER);
    }



    /**
     * Troca a lista exibida. Os apelidos aparecem em ordem alfabética (sem diferenciar maiúsculas
     * de minúsculas) e o de {@code ownNickname} ganha "(você)" e negrito. A seleção continua no
     * mesmo apelido quando ele ainda está na lista nova.
     */
    public void setUsers (List<String> nicknames, String ownNickname) {

        String previouslySelected = USERS_LIST.getSelectedValue();

        windowNickname = ownNickname;

        List<String> sorted = new ArrayList<>(nicknames);

        sorted.sort(String.CASE_INSENSITIVE_ORDER);

        USERS_MODEL.clear();

        USERS_MODEL.addAll(sorted);

//      mantém a seleção no mesmo apelido, mesmo com a lista reordenada
        
        if (previouslySelected != null) USERS_LIST.setSelectedValue(previouslySelected, false);

        setBorder(titledBorder("Usuários online (" + sorted.size() + ")"));
    }



    /**
     * Esvazia a lista (por exemplo, depois de desconectar).
     */
    public void clearUsers () {

        windowNickname = null;

        USERS_MODEL.clear();

        setBorder(titledBorder("Usuários online"));
    }



    private static Border titledBorder (String title) {

        return BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(title), BorderFactory.createEmptyBorder(2, 6, 6, 6));
    }
}