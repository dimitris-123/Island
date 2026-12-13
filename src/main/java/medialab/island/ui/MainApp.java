package medialab.island.ui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

public class MainApp extends Application {
    @Override
    public void start(Stage stage) {
        stage.setTitle("MediaLab Energy Island");
        stage.setScene(new Scene(new Pane(), 800, 500));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
