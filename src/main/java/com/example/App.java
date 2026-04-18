package com.example;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.stage.Stage;




public class App extends Application{
    private Stage primaryStage;
    private Scene dashboardScene;


    public static void main(String args[]){
        launch(args);
    }

    @Override
    public void start(Stage primStage){
        this.primaryStage = primStage;
        showHomeScreen();
    }

    public void showHomeScreen() {
        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: #f8f9fa;");

        Pane gridPane = new Pane();
        gridPane.setOpacity(0.05);
        gridPane.setMouseTransparent(true); 
        for (int i = 0; i < 1600; i += 50) {
            Line lineX = new Line(i, 0, i, 1000);
            lineX.setStroke(Color.web("#2c3e50"));
            Line lineY = new Line(0, i, 1600, i);
            lineY.setStroke(Color.web("#2c3e50"));
            gridPane.getChildren().addAll(lineX, lineY);
        }

        HBox mainLayout = new HBox(60);
        mainLayout.setAlignment(Pos.CENTER);
        mainLayout.setPadding(new Insets(40));

        root.getChildren().addAll(gridPane, mainLayout);

        VBox centerUI = new VBox(30);
        centerUI.setAlignment(Pos.CENTER);
        Text title = new Text("Physics Simulations");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 36));
        title.setFill(Color.web("#2c3e50"));


        Button blackHoleBtn = createStyledButton("Hawking Radiation", "#121212");
        blackHoleBtn.setOnAction(e -> showBlackHole());

        centerUI.getChildren().addAll(title, blackHoleBtn);
        mainLayout.getChildren().add(centerUI);

        dashboardScene = new Scene(root, 1280, 720);
        primaryStage.setTitle("Physics Simulation App");
        primaryStage.setScene(dashboardScene);
        primaryStage.setFullScreen(false);
        primaryStage.show();
    }

    public void showDashboard() {
        primaryStage.setScene(dashboardScene);
    }


    private Button createStyledButton(String text, String color) {
        Button btn = new Button(text);
        btn.setStyle("-fx-background-color: " + color + "; " +
                     "-fx-text-fill: white; " +
                     "-fx-font-size: 16px; " +
                     "-fx-font-weight: bold; " +
                     "-fx-padding: 12 24; " +
                     "-fx-background-radius: 8; " +
                     "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 10, 0, 0, 5);");
        btn.setMinWidth(280);
        btn.setCursor(javafx.scene.Cursor.HAND);
        
        // Dynamic hover effect
        btn.setOnMouseEntered(e -> btn.setStyle("-fx-background-color: derive(" + color + ", 20%); -fx-text-fill: white; -fx-font-size: 16px; -fx-font-weight: bold; -fx-padding: 12 24; -fx-background-radius: 8; -fx-scale-x: 1.05; -fx-scale-y: 1.05;"));
        btn.setOnMouseExited(e -> btn.setStyle("-fx-background-color: " + color + "; -fx-text-fill: white; -fx-font-size: 16px; -fx-font-weight: bold; -fx-padding: 12 24; -fx-background-radius: 8;"));
        
        return btn;
    }







    private void showBlackHole() {
        System.out.println("Black Hole simulation selected");
        BlackHoleSimulation sim = new BlackHoleSimulation(this);
        primaryStage.setScene(sim.getScene());
    }

}