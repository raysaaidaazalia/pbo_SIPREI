package ac.id.polinema.frontend;

import ac.id.polinema.backend.AuthService;
import ac.id.polinema.backend.User;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Kerangka bersama jendela login. Tampilan dan proses masuknya sama, sedangkan
 * pengecekan peran, halaman tujuan, dan tautan di bawah tombol ditentukan
 * oleh {@link LoginCustomer} dan {@link LoginAdmin}.
 */
abstract class LoginForm extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final int INPUT_COLUMNS = 24;
    private static final int VERTICAL_PADDING = 20;
    private static final int HORIZONTAL_PADDING = 28;
    private static final int ROW_SPACING = 3;
    private static final int BUTTON_GAP = 6;
    private static final float TITLE_SIZE = 22f;
    private static final float ROLE_SIZE = 14f;
    private static final String DIALOG_TITLE = "Login Gagal";
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;
    private static final int MAX_EMAIL_LENGTH = 150;
    private static final int MAX_FAILED_ATTEMPTS = 3;
    private static final int LOCK_SECONDS = 30;
    private static final int MILLIS_PER_SECOND = 1000;
    private static final String SUBMIT_TEXT = "Masuk ke Akun";
    private static final String REMEMBER_KEY = "ingat_email";
    private static final Logger LOGGER = Logger.getLogger(LoginForm.class.getName());
    private final transient AuthService auth;
    private final String roleLabel;
    private final String tagline;
    private int failedAttempts;
    private boolean locked;

    LoginForm(AuthService auth, String windowTitle, String roleLabel, String tagline) {
        super(windowTitle);
        this.auth = auth;
        this.roleLabel = roleLabel;
        this.tagline = tagline;
    }

    /** Memeriksa email dan kata sandi sesuai peran jendela ini. */
    abstract User masuk(String email, char[] password) throws SQLException;

    /** Dipanggil di event dispatch thread setelah login berhasil. */
    abstract void berhasil(User user);

    /** Menambahkan tautan pindah halaman di bawah tombol masuk. */
    abstract void tambahTautan(JPanel form);

    final AuthService auth() {
        return auth;
    }

    /** Menyusun isi jendela; dipanggil sekali di akhir konstruktor subclass. */
    final void bangun(String initialEmail) {
        setUndecorated(true);
        setContentPane(loginPage(initialEmail));
        RoseTheme.apply(getContentPane());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    /** Menambahkan tombol tautan ke bagian bawah form. */
    final void tautan(JPanel form, String teks, Runnable aksi) {
        JButton button = new JButton(teks);
        button.addActionListener(event -> aksi.run());
        addRow(form, button);
    }

    private JPanel loginPage(String initialEmail) {
        JPanel form = createForm();
        String rememberedEmail = loadRememberedEmail();
        JTextField email = new JTextField(initialEmail.isEmpty() ? rememberedEmail : initialEmail,
                INPUT_COLUMNS);
        JPasswordField password = new JPasswordField(INPUT_COLUMNS);
        JLabel emailError = errorLabel();
        JLabel passwordError = errorLabel();
        email.getDocument().addDocumentListener(documentListener(
                () -> emailError.setText(validateEmail(email.getText()))));
        password.getDocument().addDocumentListener(documentListener(
                () -> passwordError.setText(validatePassword(password.getPassword()))));
        JLabel title = new JLabel("Griya Sprei");
        title.setFont(title.getFont().deriveFont(Font.BOLD, TITLE_SIZE));
        JLabel role = new JLabel(roleLabel);
        role.setFont(role.getFont().deriveFont(Font.BOLD, ROLE_SIZE));
        addRow(form, title);
        addRow(form, role);
        addRow(form, new JLabel(tagline));
        addField(form, "Email *", email, emailError);
        addField(form, "Kata Sandi *", passwordPanel(password), passwordError);
        JCheckBox remember = new JCheckBox("Ingat saya");
        remember.setSelected(!rememberedEmail.isEmpty());
        remember.setToolTipText("Hanya email yang diingat; kata sandi tidak pernah disimpan.");
        addRow(form, remember);

        JButton submit = new JButton(SUBMIT_TEXT);
        submit.addActionListener(event -> attemptLogin(submit, email, password, remember,
                emailError, passwordError));
        getRootPane().setDefaultButton(submit);
        addRow(form, submit);

        tambahTautan(form);
        return form;
    }

    private void attemptLogin(JButton submit, JTextField email, JPasswordField password,
            JCheckBox remember, JLabel emailError, JLabel passwordError) {
        if (locked) {
            return;
        }
        String enteredEmail = email.getText().trim();
        char[] enteredPassword = password.getPassword();
        String invalidEmail = validateEmail(enteredEmail);
        String invalidPassword = validatePassword(enteredPassword);
        emailError.setText(invalidEmail.isEmpty() ? " " : invalidEmail);
        passwordError.setText(invalidPassword.isEmpty() ? " " : invalidPassword);
        if (!invalidEmail.isEmpty() || !invalidPassword.isEmpty()) {
            Arrays.fill(enteredPassword, '\0');
            return;
        }
        submit.setEnabled(false);
        new SwingWorker<User, Void>() {
            @Override
            protected User doInBackground() throws Exception {
                try {
                    return masuk(enteredEmail, enteredPassword);
                } finally {
                    Arrays.fill(enteredPassword, '\0');
                }
            }

            @Override
            protected void done() {
                try {
                    User user = get();
                    failedAttempts = 0;
                    saveRememberedEmail(remember.isSelected(), user.getEmail());
                    berhasil(user);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError("Proses terhenti. Silakan coba lagi.");
                } catch (ExecutionException exception) {
                    password.setText("");
                    Throwable cause = exception.getCause();
                    // Hanya salah email/kata sandi/role yang dihitung; gangguan database tidak.
                    if (cause instanceof IllegalArgumentException) {
                        failedAttempts++;
                    }
                    boolean lockNow = failedAttempts >= MAX_FAILED_ATTEMPTS;
                    showFailure(cause, lockNow);
                    if (lockNow) {
                        lock(submit);
                    }
                } finally {
                    submit.setEnabled(!locked);
                }
            }
        }.execute();
    }

    private void showFailure(Throwable cause, boolean lockNow) {
        if (cause instanceof IllegalArgumentException) {
            showError(lockNow
                    ? cause.getMessage() + "\n\nTerlalu banyak percobaan gagal. Login dikunci selama "
                            + LOCK_SECONDS + " detik."
                    : cause.getMessage());
            return;
        }
        LOGGER.log(Level.WARNING, "Gagal memproses login", cause);
        showError(cause instanceof SQLException
                ? "Database tidak dapat diakses. Periksa koneksi dan konfigurasi PostgreSQL."
                : "Terjadi kesalahan. Silakan coba lagi.");
    }

    /** Mengunci tombol masuk selama {@code LOCK_SECONDS} detik dengan hitung mundur di tombol. */
    private void lock(JButton submit) {
        locked = true;
        submit.setEnabled(false);
        int[] remaining = {LOCK_SECONDS};
        submit.setText(lockedText(remaining[0]));
        Timer timer = new Timer(MILLIS_PER_SECOND, null);
        timer.addActionListener(event -> {
            remaining[0]--;
            if (remaining[0] > 0) {
                submit.setText(lockedText(remaining[0]));
                return;
            }
            timer.stop();
            locked = false;
            failedAttempts = 0;
            submit.setText(SUBMIT_TEXT);
            submit.setEnabled(true);
        });
        timer.start();
    }

    private static String lockedText(int seconds) {
        return "Terkunci, coba lagi dalam " + seconds + " detik";
    }

    /** Kunci penyimpanan email dibedakan per halaman (customer dan admin ingat email masing-masing). */
    private String rememberKey() {
        return REMEMBER_KEY + "." + roleLabel.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    /** Membaca email yang diingat dari pengaturan pengguna; kosong bila tidak ada. */
    private String loadRememberedEmail() {
        try {
            return Preferences.userNodeForPackage(LoginForm.class).get(rememberKey(), "");
        } catch (SecurityException exception) {
            LOGGER.log(Level.WARNING, "Tidak dapat membaca email yang diingat", exception);
            return "";
        }
    }

    /** Menyimpan email bila "Ingat saya" dicentang, atau menghapusnya bila tidak. Kata sandi tidak pernah disimpan. */
    private void saveRememberedEmail(boolean remember, String email) {
        try {
            Preferences preferences = Preferences.userNodeForPackage(LoginForm.class);
            if (remember) {
                preferences.put(rememberKey(), email);
            } else {
                preferences.remove(rememberKey());
            }
            preferences.flush();
        } catch (BackingStoreException | SecurityException exception) {
            LOGGER.log(Level.WARNING, "Tidak dapat menyimpan email yang diingat", exception);
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, DIALOG_TITLE, JOptionPane.ERROR_MESSAGE);
    }

    private static JLabel errorLabel() {
        JLabel label = new JLabel(" ");
        label.setForeground(new Color(190, 35, 45));
        label.setFont(label.getFont().deriveFont(11f));
        return label;
    }

    private static String validateEmail(String value) {
        String email = value.trim();
        if (email.isEmpty()) {
            return "Email wajib diisi.";
        }
        return email.length() <= MAX_EMAIL_LENGTH && email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
                ? "" : "Masukkan email valid (maksimal 150 karakter).";
    }

    private static String validatePassword(char[] value) {
        if (value.length == 0) {
            return "Kata sandi wajib diisi.";
        }
        if (value.length < MIN_PASSWORD_LENGTH) {
            return "Kata sandi minimal 8 karakter.";
        }
        return value.length <= MAX_PASSWORD_LENGTH ? "" : "Kata sandi maksimal 128 karakter.";
    }

    private static DocumentListener documentListener(Runnable update) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                update.run();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                update.run();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                update.run();
            }
        };
    }

    private static JPanel passwordPanel(JPasswordField password) {
        JButton toggle = new JButton("Lihat");
        char hiddenEcho = password.getEchoChar();
        toggle.addActionListener(event -> {
            boolean hidden = password.getEchoChar() == hiddenEcho;
            password.setEchoChar(hidden ? (char) 0 : hiddenEcho);
            toggle.setText(hidden ? "Tutup" : "Lihat");
        });
        JPanel panel = new JPanel(new BorderLayout(BUTTON_GAP, 0));
        panel.add(password, BorderLayout.CENTER);
        panel.add(toggle, BorderLayout.EAST);
        return panel;
    }

    private static JPanel createForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(
                VERTICAL_PADDING, HORIZONTAL_PADDING, VERTICAL_PADDING, HORIZONTAL_PADDING));
        return form;
    }

    private static void addField(JPanel form, String label, Component input, JLabel error) {
        addRow(form, new JLabel(label));
        addRow(form, input);
        addRow(form, error);
    }

    private static void addRow(JPanel form, Component component) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = form.getComponentCount();
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.weightx = 1;
        constraints.insets = new Insets(ROW_SPACING, 0, ROW_SPACING, 0);
        form.add(component, constraints);
    }
}
