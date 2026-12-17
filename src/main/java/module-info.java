module com.example.wybc {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires org.apache.pdfbox;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.ikonli.feather;

    opens com.example.wybc to javafx.fxml;
    opens com.example.wybc.controller to javafx.fxml;

    exports com.example.wybc;
    exports com.example.wybc.config;
    exports com.example.wybc.controller;
    exports com.example.wybc.model;
    exports com.example.wybc.repository;
    exports com.example.wybc.service;
    exports com.example.wybc.util;
    exports com.example.wybc.view;
}
