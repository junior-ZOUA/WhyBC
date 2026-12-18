module com.example.wybc {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires java.sql;
    requires org.postgresql.jdbc;
    requires org.apache.pdfbox;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.ikonli.feather;
    // Discussion temps réel : API Jakarta WebSocket + implémentation Tyrus
    requires jakarta.websocket;
    requires jakarta.websocket.client;
    requires org.glassfish.tyrus.client;
    requires org.glassfish.tyrus.server;

    opens com.example.wybc to javafx.fxml;
    opens com.example.wybc.controller to javafx.fxml;

    exports com.example.wybc;
    exports com.example.wybc.config;
    exports com.example.wybc.controller;
    exports com.example.wybc.model;
    exports com.example.wybc.reseau;
    exports com.example.wybc.db;
    exports com.example.wybc.service;
    exports com.example.wybc.util;
    exports com.example.wybc.view;
}
