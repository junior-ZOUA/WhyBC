module com.wybc {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.postgresql.jdbc;

    // FXML charge com.wybc.controller.MainController par réflexion
    opens com.wybc.controller to javafx.fxml;

    exports com.wybc;
}
