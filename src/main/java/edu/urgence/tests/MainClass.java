package edu.urgence.tests;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainClass extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        // Démarrer directement sur le Dashboard
        Parent root = FXMLLoader.load(getClass().getResource("/Dashboard.fxml"));

        Scene scene = new Scene(root, 1200, 780);

        primaryStage.setTitle("REVIVE — Module Laboratoire & Imagerie");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(1000);
        primaryStage.setMinHeight(680);
        primaryStage.setResizable(true);
        primaryStage.show();
    }

    public static void main(String[] args) {
        Application.launch(MainClass.class, args);
    }
}
