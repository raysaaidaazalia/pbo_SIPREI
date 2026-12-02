package ac.id.polinema.frontend;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JSeparator;
import javax.swing.JTable;

/** Warna bersama untuk seluruh halaman aplikasi. */
final class RoseTheme {
    private static final Color BACKGROUND = Color.decode("#FFF1F2");
    private static final Color DARK_ROSE = Color.decode("#881337");
    private static final Color ROSE = Color.decode("#BE123C");
    private static final Color PINK = Color.decode("#E11D48");
    private static final Color WHITE = Color.WHITE;

    private RoseTheme() {
    }

    static void apply(Container root) {
        if (!(root instanceof JButton)) {
            root.setBackground(BACKGROUND);
        }
        for (Component component : root.getComponents()) {
            if (component instanceof JButton) {
                JButton button = (JButton) component;
                button.setBackground(ROSE);
                button.setForeground(WHITE);
                button.setFont(button.getFont().deriveFont(java.awt.Font.BOLD));
                button.setOpaque(true);
                button.setContentAreaFilled(true);
            } else if (component instanceof JLabel) {
                component.setForeground(DARK_ROSE);
            } else if (component instanceof JSeparator) {
                component.setForeground(PINK);
            } else if (component instanceof JTable) {
                JTable table = (JTable) component;
                table.setSelectionBackground(PINK);
                table.setSelectionForeground(WHITE);
                table.setGridColor(Color.decode("#FDA4AF"));
                table.getTableHeader().setBackground(DARK_ROSE);
                table.getTableHeader().setForeground(WHITE);
                table.getTableHeader().setOpaque(true);
            }
            if (component instanceof Container) {
                apply((Container) component);
            }
        }
    }
}
