package ac.id.polinema.frontend;

import ac.id.polinema.backend.AuthService;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/** Antarmuka Swing untuk pendaftaran akun. */
public final class Register extends JFrame {
    private static final int INPUT_COLUMNS = 24;
    private static final int VERTICAL_PADDING = 20;
    private static final int HORIZONTAL_PADDING = 28;
    private static final int ROW_SPACING = 3;
    private static final float TITLE_SIZE = 18f;
    private static final Logger LOGGER = Logger.getLogger(Register.class.getName());
    private final AuthService auth;
    private final boolean admin;

    /** Membuat jendela pendaftaran customer. */
    Register(AuthService auth) {
        this(auth, false);
    }

    /** Membuat jendela pendaftaran; {@code admin} true menambah verifikasi admin aktif. */
    Register(AuthService auth, boolean admin) {
        super(admin ? "Daftar Admin - Griya Sprei" : "Griya Sprei");
        this.auth = auth;
        this.admin = admin;
        setContentPane(registerPage());
        RoseTheme.apply(getContentPane());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(null);
    }

    /** Membuka form pendaftaran pada event dispatch thread Swing. */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Register(new AuthService()).setVisible(true));
    }

    private JPanel registerPage() {
        JPanel form = createForm();
        JTextField name = new JTextField(INPUT_COLUMNS);
        JTextField email = new JTextField(INPUT_COLUMNS);
        JTextField phone = new JTextField(INPUT_COLUMNS);
        JTextField activeAdminEmail = new JTextField(INPUT_COLUMNS);
        JPasswordField activeAdminPassword = new JPasswordField(INPUT_COLUMNS);
        JPasswordField password = new JPasswordField(INPUT_COLUMNS);
        JPasswordField confirmation = new JPasswordField(INPUT_COLUMNS);
        filterInput(name, Register::isLettersAndSpaces);
        filterInput(phone, value -> value.matches("[0-9]*"));
        addRow(form, title(admin ? "Buat Akun Admin" : "Buat Akun"));
        if (admin) {
            addField(form, "Email Admin Aktif", activeAdminEmail);
            addField(form, "Kata Sandi Admin Aktif", activeAdminPassword);
        }
        addField(form, "Nama Lengkap", name);
        addField(form, "Email", email);
        addField(form, "Nomor HP", phone);
        addField(form, "Kata Sandi (minimal 8 karakter)", password);
        addField(form, "Konfirmasi Kata Sandi", confirmation);

        JButton submit = new JButton("Daftar Akun");
        submit.addActionListener(event -> {
            String enteredName = name.getText();
            String enteredEmail = email.getText();
            String enteredPhone = phone.getText();
            String enteredAdminEmail = activeAdminEmail.getText();
            char[] enteredAdminPassword = activeAdminPassword.getPassword();
            char[] enteredPassword = password.getPassword();
            char[] enteredConfirmation = confirmation.getPassword();
            runRequest(submit, () -> {
                try {
                    if (admin) {
                        auth.registerAdmin(enteredName, enteredEmail, enteredPhone, enteredPassword,
                                enteredConfirmation, enteredAdminEmail, enteredAdminPassword);
                    } else {
                        auth.register(enteredName, enteredEmail, enteredPhone, enteredPassword,
                                enteredConfirmation);
                    }
                } finally {
                    Arrays.fill(enteredPassword, '\0');
                    Arrays.fill(enteredConfirmation, '\0');
                    Arrays.fill(enteredAdminPassword, '\0');
                }
            }, () -> {
                JOptionPane.showMessageDialog(this, "Akun berhasil dibuat. Silakan masuk.");
                openLogin(enteredEmail.trim());
            });
        });
        confirmation.addActionListener(event -> submit.doClick());
        addRow(form, submit);

        JButton toLogin = new JButton(admin ? "Sudah punya akun admin? Masuk" : "Sudah punya akun? Masuk");
        toLogin.addActionListener(event -> openLogin(""));
        addRow(form, toLogin);
        return form;
    }

    /** Menutup form pendaftaran dan membuka form login. */
    private void openLogin(String email) {
        if (admin) {
            new LoginAdmin(auth, email).setVisible(true);
        } else {
            new LoginCustomer(auth, email).setVisible(true);
        }
        dispose();
    }

    private void runRequest(JButton submit, RegistrationRequest request, Runnable onSuccess) {
        submit.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                request.run();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    onSuccess.run();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError("Proses terhenti. Silakan coba lagi.");
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    if (cause instanceof IllegalArgumentException) {
                        showError(cause.getMessage());
                    } else {
                        LOGGER.log(Level.WARNING, "Gagal memproses akun", cause);
                        showError(cause instanceof SQLException
                                ? "Database tidak dapat diakses. Periksa koneksi dan konfigurasi PostgreSQL."
                                : "Terjadi kesalahan. Silakan coba lagi.");
                    }
                } finally {
                    submit.setEnabled(true);
                }
            }
        }.execute();
    }

    @FunctionalInterface
    private interface RegistrationRequest {
        void run() throws SQLException;
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Griya Sprei", JOptionPane.ERROR_MESSAGE);
    }

    private static void filterInput(JTextField field, Predicate<String> isValid) {
        AbstractDocument document = (AbstractDocument) field.getDocument();
        document.setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attributes)
                    throws BadLocationException {
                if (text != null) {
                    replace(bypass, offset, 0, text, attributes);
                }
            }

            @Override
            public void replace(FilterBypass bypass, int offset, int length, String text,
                    AttributeSet attributes) throws BadLocationException {
                String current = bypass.getDocument().getText(0, bypass.getDocument().getLength());
                String replacement = text == null ? "" : text;
                if (isValid.test(current.substring(0, offset) + replacement
                        + current.substring(offset + length))) {
                    bypass.replace(offset, length, text, attributes);
                }
            }
        });
    }

    private static boolean isLettersAndSpaces(String value) {
        for (int index = 0; index < value.length();) {
            int codePoint = value.codePointAt(index);
            if (!Character.isLetter(codePoint) && codePoint != ' ') {
                return false;
            }
            index += Character.charCount(codePoint);
        }
        return true;
    }

    private static JPanel createForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(
                VERTICAL_PADDING, HORIZONTAL_PADDING, VERTICAL_PADDING, HORIZONTAL_PADDING));
        return form;
    }

    private static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, TITLE_SIZE));
        return label;
    }

    private static void addField(JPanel form, String label, JTextField input) {
        JLabel caption = new JLabel(label);
        caption.setLabelFor(input);
        addRow(form, caption);
        addRow(form, input);
    }

    private static void addRow(JPanel form, java.awt.Component component) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = form.getComponentCount();
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.weightx = 1;
        constraints.insets = new Insets(ROW_SPACING, 0, ROW_SPACING, 0);
        form.add(component, constraints);
    }
}
