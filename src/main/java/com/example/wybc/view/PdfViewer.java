package com.example.wybc.view;

import java.io.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

/** Lecteur PDF intégré : pages, zoom. */
final class PdfViewer {
    private PdfViewer() {}

    static void open(Window owner, String path) {
        File file = new File(path == null ? "" : path);
        if (!file.isFile()) { alert(owner, "Aucun fichier PDF disponible pour ce document."); return; }
        try {
            PDDocument doc = Loader.loadPDF(file);
            PDFRenderer renderer = new PDFRenderer(doc);
            ImageView view = new ImageView();
            view.setPreserveRatio(true);
            int[] page = {0};
            double[] width = {760};
            Label position = new Label();
            Button prev = new Button("Page précédente"), next = new Button("Page suivante");
            Button less = new Button("Zoom -"), more = new Button("Zoom +");
            Runnable render = () -> {
                try (var out = new ByteArrayOutputStream()) {
                    ImageIO.write(renderer.renderImageWithDPI(page[0], 130), "png", out);
                    view.setImage(new Image(new ByteArrayInputStream(out.toByteArray())));
                    view.setFitWidth(width[0]);
                    position.setText((page[0] + 1) + " / " + doc.getNumberOfPages());
                    prev.setDisable(page[0] == 0);
                    next.setDisable(page[0] >= doc.getNumberOfPages() - 1);
                } catch (IOException e) {
                    position.setText("Page illisible");
                }
            };
            prev.setOnAction(e -> { page[0]--; render.run(); });
            next.setOnAction(e -> { page[0]++; render.run(); });
            less.setOnAction(e -> { width[0] = Math.max(400, width[0] - 120); view.setFitWidth(width[0]); });
            more.setOnAction(e -> { width[0] = Math.min(1600, width[0] + 120); view.setFitWidth(width[0]); });
            HBox bar = new HBox(8, prev, position, next, less, more);
            bar.setAlignment(Pos.CENTER);
            bar.setPadding(new Insets(10));
            StackPane holder = new StackPane(view);
            holder.setPadding(new Insets(16));
            ScrollPane scroll = new ScrollPane(holder);
            scroll.setFitToWidth(true);
            Stage stage = new Stage();
            stage.initOwner(owner);
            stage.initModality(Modality.WINDOW_MODAL);
            stage.setTitle(file.getName());
            Scene scene = new Scene(new BorderPane(scroll, bar, null, null, null), 900, 700);
            if (owner instanceof Stage s && s.getScene() != null) scene.getStylesheets().addAll(s.getScene().getStylesheets());
            stage.setScene(scene);
            stage.setOnHidden(e -> { try { doc.close(); } catch (IOException ignored) { } });
            render.run();
            stage.show();
        } catch (IOException e) {
            alert(owner, "Impossible d'ouvrir ce PDF.");
        }
    }

    private static void alert(Window owner, String message) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, message);
        a.initOwner(owner);
        a.setHeaderText(null);
        a.showAndWait();
    }
}
