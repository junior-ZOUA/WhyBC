package com.wybc;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

/**
 * Point d'entrée JavaFX de WhyBC.
 * Les ressources sont chargées par chemin absolu de classpath :
 * src/main/resources/fxml/main-view.fxml et css/style.css.
 */
public class App extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        URL fxml = App.class.getResource("/fxml/main-view.fxml");
        if (fxml == null) {
            throw new IOException("Ressource introuvable : /fxml/main-view.fxml (vérifier src/main/resources/fxml/)");
        }
        FXMLLoader fxmlLoader = new FXMLLoader(fxml);
        Scene scene = new Scene(fxmlLoader.load(), 1280, 800);

        URL css = App.class.getResource("/css/style.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
        stage.setTitle("WyBC");
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
