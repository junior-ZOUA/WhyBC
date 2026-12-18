package com.example.wybc.view;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

import java.awt.Desktop;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Lecteur PDF intégré avec chargement et rendu sérialisés hors du thread JavaFX. */
final class PdfViewer {

    private static final double ZOOM_MIN = 0.4;
    private static final double ZOOM_MAX = 3.0;
    private static final int DPI = 140;

    private PdfViewer() {}

    static void open(Window owner, File fichier) {
        if (fichier == null || !fichier.isFile() || !Files.isReadable(fichier.toPath())) {
            alert(owner, "Aucun fichier PDF lisible n'est disponible pour ce document.");
            return;
        }
        final File pdf = fichier;

        ExecutorService moteur = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "whybc-lecteur-pdf");
            t.setDaemon(true);
            return t;
        });
        AtomicBoolean ferme = new AtomicBoolean(false);
        AtomicInteger generation = new AtomicInteger();
        PDDocument[] document = new PDDocument[1];
        PDFRenderer[] renderer = new PDFRenderer[1];
        int[] totalPages = {0};
        int[] page = {0};
        double[] zoom = {1.0};

        ImageView imageView = new ImageView();
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);
        StackPane holder = new StackPane(imageView);
        holder.setPadding(new Insets(16));
        ScrollPane scroll = new ScrollPane(holder);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(false);
        scroll.getStyleClass().add("fond-pdf");

        Label position = new Label("— / —");
        TextField pageField = new TextField("1");
        pageField.setPrefWidth(52);
        pageField.setDisable(true);
        Label indication = new Label("Chargement du PDF…");
        indication.setMaxWidth(260);
        indication.setTextOverrun(javafx.scene.control.OverrunStyle.CENTER_ELLIPSIS);

        Button precedent = new Button("◀ Préc.");
        Button suivant = new Button("Suiv. ▶");
        Button zoomMoins = new Button("−");
        Button zoomPlus = new Button("+");
        Button ajuster = new Button("100 %");
        Button enregistrer = new Button("Enregistrer…");
        Button systeme = new Button("Ouvrir système");
        for (Button bouton : new Button[]{precedent, suivant, zoomMoins, zoomPlus, ajuster, enregistrer, systeme}) {
            bouton.setDisable(true);
        }

        Runnable mettreAJourCommandes = () -> {
            precedent.setDisable(page[0] <= 0);
            suivant.setDisable(page[0] >= totalPages[0] - 1);
            pageField.setDisable(totalPages[0] <= 0);
            zoomMoins.setDisable(zoom[0] <= ZOOM_MIN);
            zoomPlus.setDisable(zoom[0] >= ZOOM_MAX);
            ajuster.setDisable(totalPages[0] <= 0);
            enregistrer.setDisable(totalPages[0] <= 0);
            systeme.setDisable(totalPages[0] <= 0);
        };

        Runnable rendre = () -> {
            if (ferme.get() || renderer[0] == null || page[0] < 0 || page[0] >= totalPages[0]) return;
            int pageDemandee = page[0];
            double zoomDemande = zoom[0];
            int idGeneration = generation.incrementAndGet();
            indication.setText("Rendu de la page " + (pageDemandee + 1) + "…");
            moteur.execute(() -> {
                try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
                    if (ferme.get()) return;
                    ImageIOHelper.ecrirePng(renderer[0].renderImageWithDPI(pageDemandee, DPI), sortie);
                    Image image = new Image(new ByteArrayInputStream(sortie.toByteArray()));
                    Platform.runLater(() -> {
                        if (ferme.get() || idGeneration != generation.get()) return;
                        imageView.setImage(image);
                        imageView.setFitWidth(image.getWidth() * zoomDemande);
                        position.setText((pageDemandee + 1) + " / " + totalPages[0]);
                        pageField.setText(String.valueOf(pageDemandee + 1));
                        indication.setText(pdf.getName() + " · " + Math.round(zoomDemande * 100) + " %");
                        mettreAJourCommandes.run();
                    });
                } catch (Exception e) {
                    Platform.runLater(() -> {
                        if (!ferme.get() && idGeneration == generation.get()) {
                            indication.setText("Impossible de lire cette page");
                            mettreAJourCommandes.run();
                        }
                    });
                }
            });
        };

        pageField.setOnAction(e -> {
            try {
                int numero = Integer.parseInt(pageField.getText().strip());
                if (numero >= 1 && numero <= totalPages[0]) {
                    page[0] = numero - 1;
                    rendre.run();
                } else {
                    pageField.setText(String.valueOf(page[0] + 1));
                }
            } catch (NumberFormatException ex) {
                pageField.setText(String.valueOf(page[0] + 1));
            }
        });
        precedent.setOnAction(e -> {
            if (page[0] > 0) { page[0]--; rendre.run(); }
        });
        suivant.setOnAction(e -> {
            if (page[0] < totalPages[0] - 1) { page[0]++; rendre.run(); }
        });
        zoomMoins.setOnAction(e -> {
            zoom[0] = Math.max(ZOOM_MIN, zoom[0] / 1.25);
            rendre.run();
        });
        zoomPlus.setOnAction(e -> {
            zoom[0] = Math.min(ZOOM_MAX, zoom[0] * 1.25);
            rendre.run();
        });
        ajuster.setOnAction(e -> { zoom[0] = 1.0; rendre.run(); });
        enregistrer.setOnAction(e -> {
            FileChooser choix = new FileChooser();
            choix.setTitle("Enregistrer le PDF");
            choix.setInitialFileName(pdf.getName());
            choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("Document PDF", "*.pdf"));
            File destination = choix.showSaveDialog(owner);
            if (destination != null) {
                try {
                    Files.copy(pdf.toPath(), destination.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ex) {
                    alert(owner, "Enregistrement impossible : " + ex.getMessage());
                }
            }
        });
        systeme.setOnAction(e -> {
            try {
                if (!Desktop.isDesktopSupported()) throw new UnsupportedOperationException();
                Desktop.getDesktop().open(pdf);
            } catch (Exception ex) {
                alert(owner, "L'ouverture dans une application externe n'est pas disponible sur ce poste.");
            }
        });

        HBox barre = new HBox(8, precedent, pageField, position, suivant,
                separateur(), zoomMoins, zoomPlus, ajuster,
                separateur(), indication, separateur(), enregistrer, systeme);
        barre.setAlignment(Pos.CENTER_LEFT);
        barre.setPadding(new Insets(10));

        Stage stage = new Stage();
        if (owner != null) stage.initOwner(owner);
        stage.initModality(Modality.NONE);
        stage.setTitle("WhyBC — Lecteur PDF : " + pdf.getName());
        Scene scene = new Scene(new BorderPane(scroll, barre, null, null, null), 920, 720);
        if (owner instanceof Stage fenetre && fenetre.getScene() != null) {
            scene.getStylesheets().addAll(fenetre.getScene().getStylesheets());
        }
        stage.setScene(scene);
        stage.setOnHidden(e -> {
            if (!ferme.compareAndSet(false, true)) return;
            generation.incrementAndGet();
            try {
                moteur.execute(() -> {
                    if (document[0] != null) {
                        try { document[0].close(); } catch (IOException ignored) { }
                        document[0] = null;
                    }
                });
            } catch (java.util.concurrent.RejectedExecutionException ignored) {
                // Le moteur est déjà arrêté : le document a été fermé à la fin du chargement.
            }
            moteur.shutdown();
        });
        stage.show();

        // Le chargement du document lui-même, pas seulement le rendu des pages, est asynchrone.
        moteur.execute(() -> {
            try {
                PDDocument charge = Loader.loadPDF(pdf);
                if (ferme.get()) {
                    charge.close();
                    return;
                }
                document[0] = charge;
                renderer[0] = new PDFRenderer(charge);
                totalPages[0] = charge.getNumberOfPages();
                if (totalPages[0] <= 0) throw new IOException("Le PDF ne contient aucune page.");
                Platform.runLater(() -> {
                    if (ferme.get()) return;
                    position.setText("1 / " + totalPages[0]);
                    indication.setText(pdf.getName() + " · " + totalPages[0]
                            + (totalPages[0] > 1 ? " pages" : " page"));
                    mettreAJourCommandes.run();
                    rendre.run();
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    if (!ferme.get()) {
                        stage.close();
                        alert(owner, "Impossible d'ouvrir ce PDF : fichier illisible ou corrompu.");
                    }
                });
            }
        });
    }

    private static Region separateur() {
        Region r = new Region();
        r.setPrefWidth(8);
        return r;
    }

    private static void alert(Window owner, String message) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, message);
        if (owner != null) a.initOwner(owner);
        a.setHeaderText(null);
        a.showAndWait();
    }

    /** Isolates the AWT image encoder from the JavaFX user interface. */
    private static final class ImageIOHelper {
        private static void ecrirePng(java.awt.image.BufferedImage image, ByteArrayOutputStream sortie) throws IOException {
            if (!javax.imageio.ImageIO.write(image, "png", sortie)) {
                throw new IOException("Encodeur PNG indisponible.");
            }
        }
    }
}
