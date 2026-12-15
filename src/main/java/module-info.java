module com.example.wybc {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.example.wybc to javafx.fxml;
    exports com.example.wybc;
}