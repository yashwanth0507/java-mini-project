package gui;

import model.Bill;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public final class BillDialog {
    private BillDialog() { }

    public static void show(Component parent, Bill bill) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "Bill No. " + bill.getBillId(), Dialog.ModalityType.APPLICATION_MODAL);

        JTextArea area = new JTextArea(bill.toText());
        area.setEditable(false);
        area.setFont(Theme.MONO);
        area.setBackground(Color.WHITE);
        area.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        area.setCaretPosition(0);

        JButton save = Theme.button("Save as text file");
        save.addActionListener(e -> saveToFile(dialog, bill));
        JButton close = Theme.secondaryButton("Close");
        close.addActionListener(e -> dialog.dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        buttons.setBackground(Theme.BG);
        buttons.add(save);
        buttons.add(close);

        dialog.setLayout(new BorderLayout());
        dialog.add(new JScrollPane(area), BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        dialog.setSize(540, 580);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static void saveToFile(JDialog dialog, Bill bill) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("bill_" + bill.getBillId() + ".txt"));
        if (chooser.showSaveDialog(dialog) == JFileChooser.APPROVE_OPTION) {
            try {
                Files.writeString(chooser.getSelectedFile().toPath(), bill.toText());
                Theme.showInfo(dialog, "Bill saved.");
            } catch (IOException ex) {
                Theme.showError(dialog, "Could not save the file: " + ex.getMessage());
            }
        }
    }
}
