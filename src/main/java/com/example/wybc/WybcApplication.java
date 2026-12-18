package com.example.wybc;

import com.example.wybc.config.AppConfig;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;

public class WybcApplication extends Application {
    private com.example.wybc.controller.MainController controller;

    @Override
    public void start(Stage stage) throws IOException {
        com.example.wybc.util.Erreurs.installer();
        FXMLLoader fxmlLoader = new FXMLLoader(WybcApplication.class.getResource(AppConfig.FXML_MAIN));
        Parent view = fxmlLoader.load();
        controller = fxmlLoader.getController();

        Rectangle2D vb = Screen.getPrimary().getVisualBounds();
        double width = Math.min(AppConfig.maxWidth(), Math.max(AppConfig.minWidth(), vb.getWidth() * AppConfig.screenRatio()));
        double height = Math.min(AppConfig.maxHeight(), Math.max(AppConfig.minHeight(), vb.getHeight() * AppConfig.screenRatio()));

        Scene scene = new Scene(view, width, height);
        scene.getStylesheets().add(WybcApplication.class.getResource(AppConfig.CSS_MAIN).toExternalForm());

        stage.setTitle(AppConfig.appName());
        stage.setMinWidth(Math.min(AppConfig.minWidth(), vb.getWidth() * 0.85));
        stage.setMinHeight(Math.min(AppConfig.minHeight(), vb.getHeight() * 0.85));
        stage.setScene(scene);


        stage.setX(vb.getMinX() + (vb.getWidth() - width) / 2);
        stage.setY(vb.getMinY() + (vb.getHeight() - height) / 2);
        stage.setMaximized(true);
        stage.show();
    }

    @Override
    public void stop() {
        if (controller != null) controller.shutdown();
    }
}
