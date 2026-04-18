package com.example;

import javafx.animation.AnimationTimer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.control.CheckBox;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class BlackHoleSimulation {

    // ========================================================================
    // GLOBAL ENVIRONMENT
    // ========================================================================
    private double canvasWidth = 900;
    private double canvasHeight = 720;
    private double centerX = canvasWidth / 2;
    private double centerY = canvasHeight / 2;
    private final Random random = new Random();

    // ========================================================================
    // 1. SPACE TIME GRID
    // ========================================================================
    private static final double GRID_Y_OFFSET = 200;
    private static final int GRID_RES = 32;
    private final double[][][] cachedVerts = new double[GRID_RES + 1][GRID_RES + 1][3];
    private final boolean[][] vertsVisible = new boolean[GRID_RES + 1][GRID_RES + 1];
    private boolean showGrid = true;

    private double gravityWellDepth(double wx, double wz, double wellStrength) {
        double r = Math.sqrt(wx * wx + wz * wz);
        double depth = (wellStrength * 35) / (r + 25);
        return Math.min(depth, wellStrength * 1.5) + GRID_Y_OFFSET;
    }

    private void drawSpacetimeGrid(GraphicsContext gc) {
        if (!showGrid) return;

        double massRatio = (initialMassSolar * MSOLAR) / Math.max(currentMassKg, 1.0);
        boolean isFinalStage = massRatio > 4.0;
        double rs_px = visualRsPx;
        double wellStrength = rs_px * 2.2;

        double gridHalfSize = 350;
        double spacing = (gridHalfSize * 2) / GRID_RES;

        double peakDepth = gravityWellDepth(0, 0, wellStrength);
        double worldYOffset = -peakDepth * 0.30;

        for (int i = 0; i <= GRID_RES; i++) {
            for (int j = 0; j <= GRID_RES; j++) {
                double wx = (i - GRID_RES / 2.0) * spacing;
                double wz = (j - GRID_RES / 2.0) * spacing;
                double wy = gravityWellDepth(wx, wz, wellStrength) + worldYOffset;
                vertsVisible[i][j] = project3D(wx, wy, wz, cachedVerts[i][j]);
            }
        }

        Color gridColor = isFinalStage 
            ? Color.web("#ff2266", 0.35) 
            : Color.web("#b44dff", 0.30);
            
        for (int j = 0; j <= GRID_RES; j++) {
            gc.beginPath();
            boolean started = false;
            boolean isBoundary = (j == 0 || j == GRID_RES);
            gc.setStroke(isBoundary ? Color.web("#e0d0ff", 0.6) : gridColor);
            gc.setLineWidth(isBoundary ? 1.5 : 0.8);

            for (int i = 0; i <= GRID_RES; i++) {
                if (!vertsVisible[i][j]) { started = false; continue; }
                double[] v = cachedVerts[i][j];
                if (!started) { gc.moveTo(v[0], v[1]); started = true; }
                else gc.lineTo(v[0], v[1]);
            }
            gc.stroke();
        }

        for (int i = 0; i <= GRID_RES; i++) {
            gc.beginPath();
            boolean started = false;
            boolean isBoundary = (i == 0 || i == GRID_RES);
            gc.setStroke(isBoundary ? Color.web("#e0d0ff", 0.6) : gridColor);
            gc.setLineWidth(isBoundary ? 1.5 : 0.8);

            for (int j = 0; j <= GRID_RES; j++) {
                if (!vertsVisible[i][j]) { started = false; continue; }
                double[] v = cachedVerts[i][j];
                if (!started) { gc.moveTo(v[0], v[1]); started = true; }
                else gc.lineTo(v[0], v[1]);
            }
            gc.stroke();
        }
    }

    // ========================================================================
    // 2. CAMERA ROTATION
    // ========================================================================
    private static final double CAM_PITCH = Math.toRadians(-25);
    private static final double CAM_YAW   = Math.toRadians(12);
    private static final double CAM_DIST  = 650;
    private static final double FOV       = 720;

    private double viewTheta = 12.0; 
    private double viewPhi = -25.0;   
    private double targetViewTheta = 12.0;
    private double targetViewPhi = -25.0;
    private double initialViewTheta = 0;
    private double initialViewPhi = 0;
    
    private double viewOffsetX = 0;
    private double viewOffsetY = 0;
    private double targetViewOffsetX = 0;
    private double targetViewOffsetY = 0;
    private double dragStartX = 0;
    private double dragStartY = 0;
    private double initialViewOffsetX = 0;
    private double initialViewOffsetY = 0;

    private final double[] tempProjBh = new double[3];
    private final double[] tempProjP1 = new double[3];
    private final double[] tempProjP2 = new double[3];

    private boolean project3D(double wx, double wy, double wz, double[] out) {
        double radYaw = Math.toRadians(viewTheta);
        double radPitch = Math.toRadians(viewPhi);

        double cosY = Math.cos(radYaw), sinY = Math.sin(radYaw);
        double rx =  wx * cosY + wz * sinY;
        double rz = -wx * sinY + wz * cosY;
        double ry =  wy;

        double cosP = Math.cos(radPitch), sinP = Math.sin(radPitch);
        double ry2 = ry * cosP - rz * sinP;
        double rz2 = ry * sinP + rz * cosP;

        rz2 += CAM_DIST;
        if (rz2 <= 1) return false;

        out[0] = (rx / rz2) * FOV + centerX;
        out[1] = (ry2 / rz2) * FOV + centerY;
        out[2] = rz2;
        return true;
    }

    // ========================================================================
    // 3. BLACK HOLE SETUP
    // ========================================================================
    private static final double G = 6.67430e-11;
    private static final double C = 3e8;
    private static final double KB = 1.38065e-23;
    private static final double H_BAR = 1.05457e-34;
    private static final double MSOLAR = 1.98847e30;
    private static final double LP2 = Math.sqrt(G * H_BAR / Math.pow(C, 3)); 

    private double initialMassSolar = 10.0;
    private double currentMassKg;
    private double rs;
    private double entropy;
    private double coreActivity = 0;
    private double visualRsPx = -1;

    private double getRsPixels() {
        return (rs / 3000.0) * 20.0;
    }

    private void drawBlackHole(GraphicsContext gc) {
        double rs_px = visualRsPx; 
        double massRatio = (initialMassSolar * MSOLAR) / Math.max(currentMassKg, 1.0);
        boolean isFinalStage = massRatio > 4.0; 

        double wellStrength = rs_px * 2.2;
        double peakDepth = gravityWellDepth(0, 0, wellStrength);
        double worldYOffset = -peakDepth * 0.30;
        
        // Shift the black hole further upward (negative Y) so the curvature is fully visible beneath it, even at high mass
        double bhWorldY = gravityWellDepth(0, 0, wellStrength) + worldYOffset; 
        boolean bhVisible = project3D(0, bhWorldY, 0, tempProjBh);

        if (bhVisible) {
            double bhX = tempProjBh[0];
            double bhY = tempProjBh[1];
            double bhDepth = tempProjBh[2];
            double scale = FOV / bhDepth;
            double s_rs = rs_px * scale;

            Color glowColor = isFinalStage ? Color.web("#ff0044", 0.5) : Color.web("#cc44ff", 0.25);
            Color edgeColor = isFinalStage ? Color.web("#ff3366", 1.0) : Color.web("#ff44aa", 1.0);

            if (!isCombusted) {
                RadialGradient outerGlow = new RadialGradient(0, 0, bhX, bhY, s_rs * 3.0, false, CycleMethod.NO_CYCLE,
                        new Stop(0, glowColor),
                        new Stop(0.3, Color.web("#6b21a8", 0.12)),
                        new Stop(0.6, Color.web("#4b0082", 0.06)),
                        new Stop(1, Color.TRANSPARENT));
                gc.setFill(outerGlow);
                gc.fillOval(bhX - s_rs * 3.0, bhY - s_rs * 3.0, s_rs * 6, s_rs * 6);

                gc.setLineWidth(isFinalStage ? 3.0 * scale : 2.5 * scale);
                gc.setStroke(edgeColor);
                gc.strokeOval(bhX - s_rs - 1, bhY - s_rs - 1, (s_rs + 1) * 2, (s_rs + 1) * 2);

                gc.setLineWidth(6 * scale);
                gc.setStroke(Color.web("#ff44aa", 0.2));
                gc.strokeOval(bhX - s_rs - 3, bhY - s_rs - 3, (s_rs + 3) * 2, (s_rs + 3) * 2);

                RadialGradient bhGradient = new RadialGradient(0, 0, bhX, bhY, s_rs, false, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.BLACK),
                        new Stop(0.92, Color.BLACK),
                        new Stop(1, Color.web("#1a0025"))); 
                gc.setFill(bhGradient);
                gc.fillOval(bhX - s_rs, bhY - s_rs, s_rs * 2, s_rs * 2);
            } else if (combustionPulse > 0) {
                double pulseR = (1.0 - combustionPulse) * 400 * scale;
                gc.setStroke(Color.web("#ff0000", combustionPulse));
                gc.setLineWidth(4 * scale);
                gc.strokeOval(bhX - pulseR, bhY - pulseR, pulseR * 2, pulseR * 2);
                
                gc.setFill(new RadialGradient(0, 0, bhX, bhY, pulseR, false, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#ff0000", combustionPulse * 0.4)),
                        new Stop(1, Color.TRANSPARENT)));
                gc.fillOval(bhX - pulseR, bhY - pulseR, pulseR * 2, pulseR * 2);
            }

            if (currentMassKg < 1e26 && currentMassKg > 0) {
                gc.setFill(Color.web("#e94560", 0.8));
                gc.setFont(Font.font("Orbitron", FontWeight.BOLD, 18 * scale));
                gc.fillText("EVAPORATION BURST", bhX - 110 * scale, bhY - s_rs - 40 * scale);
            }
        }
    }

    // ========================================================================
    // 4. PARTICLES SETUP
    // ========================================================================
    static class AbsorptionBurst {
        double x, y;
        double age = 0;
        double maxAge = 30;
        double maxRadius = 35;
        int debrisCount = 8;
        double[] debrisAngles;
        Color burstColor;

        AbsorptionBurst(double x, double y, Random rng) {
            this.x = x;
            this.y = y;
            this.burstColor = Color.web("#e94560");
            debrisAngles = new double[debrisCount];
            for (int i = 0; i < debrisCount; i++) {
                debrisAngles[i] = rng.nextDouble() * 2 * Math.PI;
            }
        }

        boolean update(double dt) {
            age += dt;
            return age >= maxAge;
        }

        void draw(GraphicsContext gc) {
            double progress = age / maxAge; 
            double alpha = 1.0 - progress;
            if (alpha <= 0) return;

            double ringR = progress * maxRadius;
            gc.setStroke(Color.web("#e94560", alpha * 0.8));
            gc.setLineWidth(2.5 * (1.0 - progress));
            gc.strokeOval(x - ringR, y - ringR, ringR * 2, ringR * 2);

            double coreR = ringR * 0.4;
            gc.setFill(new RadialGradient(0, 0, x, y, coreR + 5, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#ff6b6b", alpha * 0.6)),
                    new Stop(0.5, Color.web("#e94560", alpha * 0.3)),
                    new Stop(1, Color.TRANSPARENT)));
            gc.fillOval(x - coreR - 5, y - coreR - 5, (coreR + 5) * 2, (coreR + 5) * 2);

            for (int i = 0; i < debrisCount; i++) {
                double dist = ringR * (0.6 + 0.4 * Math.sin(debrisAngles[i] * 3));
                double dx = Math.cos(debrisAngles[i]) * dist;
                double dy = Math.sin(debrisAngles[i]) * dist;
                double sz = 2.5 * (1.0 - progress);
                if (sz > 0.3) {
                    gc.setFill(Color.web("#ff4757", alpha * 0.9));
                    gc.fillOval(x + dx - sz / 2, y + dy - sz / 2, sz, sz);
                }
            }
        }
    }

    static class ParticlePair {
        double x, y;
        double vx1, vy1; 
        double vx2, vy2; 
        double x1, y1, x2, y2;
        boolean split = false;
        double opacity = 1.0;
        boolean absorbed = false;
        boolean reachedSingularity = false;
        boolean escaped = false;
        boolean isReal = false; 
        boolean penetrating = false; 
        double penetrationDepth = 0;  
        double burstX, burstY;        
        boolean burstTriggered = false;

        ParticlePair(double x, double y, double angle) {
            this.x = x; this.y = y;
            this.x1 = x; this.y1 = y;
            this.x2 = x; this.y2 = y;
            
            double speed = 0.3; 
            this.vx1 = Math.cos(angle) * speed;
            this.vy1 = Math.sin(angle) * speed;
            this.vx2 = -vx1;
            this.vy2 = -vy1;
        }

        void update(double rs_px, double centerX, double centerY, double dt) {
            x1 += vx1 * dt;
            y1 += vy1 * dt;

            double r1 = Math.sqrt(Math.pow(x1 - centerX, 2) + Math.pow(y1 - centerY, 2));
            double r2 = Math.sqrt(Math.pow(x2 - centerX, 2) + Math.pow(y2 - centerY, 2));
            
            if (r1 > 400) escaped = true;
            
            if (!absorbed && !penetrating && r2 < rs_px) {
                penetrating = true;
                isReal = true;
            }

            if (penetrating && !absorbed) {
                double dx = centerX - x2;
                double dy = centerY - y2;
                double dist = Math.sqrt(dx * dx + dy * dy);
                double speed = 1.5 + (200.0 / (dist + 10.0));
                vx2 = (dx / dist) * speed;
                vy2 = (dy / dist) * speed;
                x2 += vx2 * dt;
                y2 += vy2 * dt;
                penetrationDepth += speed * dt;

                double maxPenetration = rs_px * 0.80;
                if (penetrationDepth >= maxPenetration || dist < 4) {
                    absorbed = true;
                    burstX = x2;
                    burstY = y2;
                    burstTriggered = true;
                }
            }

            if (absorbed && !reachedSingularity) {
                double dx = centerX - x2;
                double dy = centerY - y2;
                double dist = Math.sqrt(dx*dx + dy*dy);
                
                double currentSpeed = 1.0 + (500.0 / (dist + 10.0)); 

                if (dist < 4 || dist < currentSpeed * dt) {
                    reachedSingularity = true;
                } else {
                    vx2 = (dx / dist) * currentSpeed;
                    vy2 = (dy / dist) * currentSpeed;
                    x2 += vx2 * dt;
                    y2 += vy2 * dt;
                }
            } else if (!absorbed && !penetrating) {
                x2 += vx2 * dt;
                y2 += vy2 * dt;
            }
            
            if (!absorbed) opacity -= 0.005 * dt;
            else opacity -= 0.05 * dt; 
        }
    }

    private final List<ParticlePair> pairs = new ArrayList<>();
    private final List<AbsorptionBurst> bursts = new ArrayList<>();
    private boolean isCombusted = false;
    private double combustionPulse = 0; 

    private void drawParticles(GraphicsContext gc) {
        double rs_px = visualRsPx;
        double massRatio = (initialMassSolar * MSOLAR) / Math.max(currentMassKg, 1.0);
        boolean isFinalStage = massRatio > 4.0;
        double wellStrength = rs_px * 2.2;
        double peakDepth = gravityWellDepth(0, 0, wellStrength);
        double worldYOffset = -peakDepth * 0.30;

        for (ParticlePair p : pairs) {
            double wx = p.x1 - centerX;
            double wz = p.y1 - centerY;
            double wy = gravityWellDepth(wx, wz, wellStrength) + worldYOffset;
            boolean p1Visible = project3D(wx, wy, wz, tempProjP1);

            double wx2 = p.x2 - centerX;
            double wz2 = p.y2 - centerY;
            double wy2 = gravityWellDepth(wx2, wz2, wellStrength) + worldYOffset;
            boolean p2Visible = project3D(wx2, wy2, wz2, tempProjP2);

            if (!p1Visible && !p2Visible) continue;

            double radius = p.isReal ? 5 : 3.5;
            double glowSize = p.isReal ? 10 : 6;
            double intensityMultiplier = isFinalStage ? 0.3 : 1.0; 

            if (p1Visible && !p.escaped && !isCombusted) {
                double px = tempProjP1[0], py = tempProjP1[1], pd = tempProjP1[2];
                double scale = FOV / pd;
                double sR = radius * scale;
                double sG = glowSize * scale;

                gc.setFill(new RadialGradient(0, 0, px, py, sG, false, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#00d4ff", p.opacity * 0.6 * intensityMultiplier)),
                        new Stop(1, Color.TRANSPARENT)));
                gc.fillOval(px - sG, py - sG, sG * 2, sG * 2);
                
                gc.setFill(Color.web("#00d4ff", p.opacity * intensityMultiplier));
                gc.fillOval(px - sR/2.0, py - sR/2.0, sR, sR);
            }
            
            if (p2Visible && (!p.absorbed || p.penetrating) && (!p.escaped || isCombusted)) {
                double px = tempProjP2[0], py = tempProjP2[1], pd = tempProjP2[2];
                double scale = FOV / pd;
                double sR = radius * 0.8 * scale; 
                double sG = glowSize * scale;
                
                double penetrationGlow = p.penetrating ? 1.5 : 1.0;
                gc.setFill(new RadialGradient(0, 0, px, py, sG * penetrationGlow, false, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#e94560", p.opacity * 0.5 * penetrationGlow)),
                        new Stop(0.5, Color.web("#ff6b6b", p.opacity * 0.2)),
                        new Stop(1, Color.TRANSPARENT)));
                gc.fillOval(px - sG * penetrationGlow, py - sG * penetrationGlow, 
                           sG * 2 * penetrationGlow, sG * 2 * penetrationGlow);

                gc.setFill(Color.web("#e94560", p.opacity));
                gc.fillOval(px - sR/2.0, py - sR/2.0, sR, sR);
            }
            
            if (p1Visible && p2Visible && !p.isReal && p.opacity > 0.8) {
                gc.setStroke(Color.web("#ffffff", p.opacity - 0.8));
                gc.strokeLine(tempProjP1[0], tempProjP1[1], tempProjP2[0], tempProjP2[1]);
            }
        }
    }

    // ========================================================================
    // 5. STARS SETUP
    // ========================================================================
    static class Star {
        double x, y, size, flickerOffset;
        Star(double x, double y, double size, double flickerOffset) {
            this.x = x; this.y = y; this.size = size; this.flickerOffset = flickerOffset;
        }
    }

    private final List<Star> stars = new ArrayList<>();

    private void drawStars(GraphicsContext gc) {
        double nowSec = System.nanoTime() / 1_000_000_000.0;
        for (Star s : stars) {
            double alpha = 0.3 + 0.4 * Math.abs(Math.sin(nowSec + s.flickerOffset));
            gc.setFill(Color.web("#ffffff", alpha));
            gc.fillOval(s.x, s.y, s.size, s.size);
        }
    }

    // ========================================================================
    // 6. PHYSICS & PROCESS UPDATE
    // ========================================================================
    private void updatePhysics(double dt) {
        if (currentMassKg <= 0) {
            if (!isCombusted) {
                isCombusted = true;
                combustionPulse = 1.0; 
                pairs.removeIf(p -> !p.isReal); 
            }
            if (combustionPulse > 0) combustionPulse -= 0.02 * dt;
            processParticles(dt);
            return;
        }

        rs = (2 * G * currentMassKg) / Math.pow(C, 2);
        double area = 4 * Math.PI * Math.pow(rs, 2);
        entropy = (area * KB) / (4 * LP2);

        if (frameCount % 3 == 0) {
            massLabel.setText(String.format("Mass: %.3f M☉", currentMassKg / MSOLAR));
            rsLabel.setText(String.format("Schwarzschild radius: %.2f km", rs / 1000.0));
            entropyLabel.setText(String.format("Entropy: %.2e J/K", entropy));
        }

        double massRatio = (initialMassSolar * MSOLAR) / Math.max(currentMassKg, 1e25);
        double dynamicLossRate = 1e28 * Math.pow(massRatio, 2); 
        double tRatio = Math.min(massRatio * 1.5, 30.0); 
        
        currentMassKg -= (dynamicLossRate * dt * 0.05); 

        if (pairs.size() < 150 && random.nextDouble() < 0.15 * dt * tRatio) {
            double angle = random.nextDouble() * 2 * Math.PI;
            double rs_px = visualRsPx;
            double spawnR = rs_px + 25 + random.nextDouble() * 15; 
            double x = centerX + spawnR * Math.cos(angle);
            double y = centerY + spawnR * Math.sin(angle);
            pairs.add(new ParticlePair(x, y, angle));
        }

        processParticles(dt);
    }

    private void processParticles(double dt) {
        double massRatio = (initialMassSolar * MSOLAR) / Math.max(currentMassKg, 1e25);
        double dynamicLossRate = 1e28 * Math.pow(massRatio, 2); 

        Iterator<ParticlePair> it = pairs.iterator();
        while (it.hasNext()) {
            ParticlePair p = it.next();
            p.update(getRsPixels(), centerX, centerY, dt);
            
            if (p.burstTriggered) {
                p.burstTriggered = false;
            }
            
            if (p.reachedSingularity) { 
                currentMassKg -= dynamicLossRate * dt;
                it.remove();
            } else if (p.escaped || p.opacity <= 0) {
                it.remove();
            }
        }
        
        if (coreActivity > 0) coreActivity -= 0.1 * dt;
        if (currentMassKg < 0) currentMassKg = 0;
    }

    // ========================================================================
    // 7. CONTROL PANE LAYOUT MANAGER
    // ========================================================================
    private Label massLabel;
    private Label rsLabel;
    private Label entropyLabel;
    private Label infoLabel;
    private Slider thetaSlider;
    private Slider phiSlider;

    private VBox createControlPanel() {
        VBox panel = new VBox(20);
        panel.setPadding(new Insets(30, 20, 30, 20));
        panel.setPrefWidth(380);
        panel.setStyle("-fx-background-color: #1a1a2e; -fx-border-color: #303050; -fx-border-width: 0 0 0 2;");
        panel.setAlignment(Pos.TOP_CENTER);

        Label title = new Label("Hawking Radiation");
        title.setFont(Font.font("Orbitron", FontWeight.BOLD, 28));
        title.setTextFill(Color.web("#e94560"));

        VBox dataBox = new VBox(15);
        dataBox.setPadding(new Insets(20));
        dataBox.setStyle("-fx-background-color: #16213e; -fx-background-radius: 10; -fx-border-color: #0f3460; -fx-border-radius: 10;");

        massLabel = createDataLabel("Mass: ");
        rsLabel = createDataLabel("Schwarzschild Radius: ");
        entropyLabel = createDataLabel("Entropy (S): ");
        dataBox.getChildren().addAll(massLabel, rsLabel, entropyLabel);

        Label sliderLabel = new Label("Initial Mass (Solar Masses)");
        sliderLabel.setTextFill(Color.WHITE);
        Slider massSlider = new Slider(1, 50, initialMassSolar);
        massSlider.setShowTickLabels(true);
        massSlider.setShowTickMarks(true);
        massSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            initialMassSolar = newVal.doubleValue();
            currentMassKg = initialMassSolar * MSOLAR;
            pairs.clear();
        });

        Label timeLabel = new Label("Time Scale: 1.0x");
        timeLabel.setTextFill(Color.WHITE);
        Slider timeSlider = new Slider(0.1, 2.0, 0.25);
        timeSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            timeScale = newVal.doubleValue();
            timeLabel.setText(String.format("Time Scale: %.1fx", timeScale));
        });

        Label rotationLabel = new Label("Azimuth (θ): 12°");
        rotationLabel.setTextFill(Color.WHITE);
        thetaSlider = new Slider(0, 360, 12);
        thetaSlider.setShowTickLabels(true);
        thetaSlider.setShowTickMarks(true);
        thetaSlider.setMajorTickUnit(90);
        thetaSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            targetViewTheta = newVal.doubleValue();
            rotationLabel.setText(String.format("Azimuth (θ): %.0f°", targetViewTheta));
        });

        Label pitchLabel = new Label("Elevation (φ): -25°");
        pitchLabel.setTextFill(Color.WHITE);
        phiSlider = new Slider(-89, 89, -25);
        phiSlider.setShowTickLabels(true);
        phiSlider.setShowTickMarks(true);
        phiSlider.setMajorTickUnit(45);
        phiSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            targetViewPhi = newVal.doubleValue();
            pitchLabel.setText(String.format("Elevation (φ): %.0f°", targetViewPhi));
        });

        VBox slidersBox = new VBox(10);
        slidersBox.setAlignment(Pos.CENTER);
        slidersBox.getChildren().addAll(sliderLabel, massSlider, timeLabel, timeSlider, rotationLabel, thetaSlider, pitchLabel, phiSlider);

        HBox playbackControls = new HBox(10);
        playbackControls.setAlignment(Pos.CENTER);

        Button playBtn = new Button("Play");
        playBtn.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-min-width: 60;");
        playBtn.setOnAction(e -> isPaused = false);

        Button pauseBtn = new Button("Pause");
        pauseBtn.setStyle("-fx-background-color: #34495e; -fx-text-fill: white; -fx-min-width: 60;");
        pauseBtn.setOnAction(e -> isPaused = true);

        Button resetBtn = new Button("Reset");
        resetBtn.setStyle("-fx-background-color: #e94560; -fx-text-fill: white; -fx-min-width: 60;");
        resetBtn.setOnAction(e -> {
            currentMassKg = initialMassSolar * MSOLAR;
            pairs.clear();
            bursts.clear();
            coreActivity = 0;
            isCombusted = false;
            isPaused = true;
            lastTime = -1; 
            viewOffsetX = 0;
            viewOffsetY = 0;
            targetViewOffsetX = 0;
            targetViewOffsetY = 0;
            targetViewTheta = 12.0;
            targetViewPhi = -25.0;
            viewTheta = 12.0;
            viewPhi = -25.0;
            if (thetaSlider != null) thetaSlider.setValue(12.0);
            if (phiSlider != null) phiSlider.setValue(-25.0);
        });

        Button backBtn = new Button("Back");
        backBtn.setStyle("-fx-background-color: #e94560; -fx-text-fill: white; -fx-min-width: 60;");
        backBtn.setOnAction(e -> {
            timer.stop();
            mainApp.showHomeScreen();
        });

        playbackControls.getChildren().addAll(playBtn, pauseBtn, resetBtn, backBtn);

        CheckBox gridToggle = new CheckBox("Show Spacetime Grid");
        gridToggle.setSelected(true);
        gridToggle.setTextFill(Color.WHITE);
        gridToggle.setStyle("-fx-font-size: 14px;");
        gridToggle.setOnAction(e -> showGrid = gridToggle.isSelected());

        VBox legendBox = new VBox(5);
        legendBox.setAlignment(Pos.CENTER_LEFT);
        legendBox.setPadding(new Insets(10));
        legendBox.setStyle("-fx-background-color: #16213e; -fx-border-color: #0f3460; -fx-border-radius: 5; -fx-background-radius: 5;");
        Label legendTitle = new Label("Particle Legend");
        legendTitle.setTextFill(Color.LIGHTGRAY);
        legendTitle.setFont(Font.font("Orbitron", FontWeight.BOLD, 14));
        Label newlble = new Label("Virtual Particle represented in (Blue and Red particle)");
        newlble.setTextFill(Color.LIGHTGRAY);
        newlble.setFont(Font.font("Orbitron", FontWeight.BOLD, 12));

        Label blueLegend = new Label("● Blue Particle: Particle");
        blueLegend.setTextFill(Color.web("#00d4ff"));
        Label redLegend = new Label("● Red Particle: Anti-Particles");
        redLegend.setTextFill(Color.web("#e94560"));
        legendBox.getChildren().addAll(legendTitle, newlble, blueLegend, redLegend);

        infoLabel = new Label("Virtual particles appear at the boundary. The negative energy particle falls in, reducing mass.");
        infoLabel.setTextFill(Color.LIGHTGRAY);
        infoLabel.setWrapText(true);
        infoLabel.setAlignment(Pos.CENTER);
        infoLabel.setStyle("-fx-font-style: italic;");

        panel.getChildren().addAll(title, dataBox, slidersBox, playbackControls, gridToggle, legendBox, infoLabel);
        return panel;
    }

    private Label createDataLabel(String prefix) {
        Label label = new Label(prefix);
        label.setTextFill(Color.web("#00d4ff"));
        label.setFont(Font.font("Consolas", 14));
        return label;
    }

    // ========================================================================
    // 8. ANIMATION LOOP & INIT
    // ========================================================================
    private Scene scene;
    private final App mainApp;
    private AnimationTimer timer;
    private boolean isPaused = true; 
    private double timeScale = 1.0;
    private long lastTime = -1;
    private long frameCount = 0;

    public BlackHoleSimulation(App mainApp) {
        this.mainApp = mainApp;
        this.currentMassKg = initialMassSolar * MSOLAR;
        
        for (int i = 0; i < 400; i++) {
            stars.add(new Star(random.nextDouble() * 4000, random.nextDouble() * 3000, 
                               random.nextDouble() * 2, random.nextDouble() * 100));
        }

        Canvas canvas = new Canvas(canvasWidth, canvasHeight);
        Pane canvasContainer = new Pane(canvas);
        canvas.widthProperty().bind(canvasContainer.widthProperty());
        canvas.heightProperty().bind(canvasContainer.heightProperty());
        
        canvas.widthProperty().addListener((obs, oldVal, newVal) -> {
            canvasWidth = newVal.doubleValue();
            centerX = canvasWidth / 2;
        });
        canvas.heightProperty().addListener((obs, oldVal, newVal) -> {
            canvasHeight = newVal.doubleValue();
            centerY = canvasHeight / 2;
        });

        GraphicsContext gc = canvas.getGraphicsContext2D();

        canvas.setOnMousePressed(e -> {
            dragStartX = e.getX();
            dragStartY = e.getY();
            initialViewTheta = targetViewTheta;
            initialViewPhi = targetViewPhi;
            if (isPaused && e.isSecondaryButtonDown()) {
                initialViewOffsetX = targetViewOffsetX;
                initialViewOffsetY = targetViewOffsetY;
            }
        });

        canvas.setOnMouseDragged(e -> {
            if (isPaused && e.isSecondaryButtonDown()) {
                targetViewOffsetX = initialViewOffsetX + (e.getX() - dragStartX);
                targetViewOffsetY = initialViewOffsetY + (e.getY() - dragStartY);
            } else {
                double deltaX = e.getX() - dragStartX;
                double deltaY = e.getY() - dragStartY;
                
                targetViewTheta = (initialViewTheta + deltaX * 0.5) % 360;
                if (targetViewTheta < 0) targetViewTheta += 360;
                
                targetViewPhi = initialViewPhi - deltaY * 0.5;
                if (targetViewPhi > 89) targetViewPhi = 89;
                if (targetViewPhi < -89) targetViewPhi = -89;

                if (thetaSlider != null) thetaSlider.setValue(targetViewTheta);
                if (phiSlider != null) phiSlider.setValue(targetViewPhi);
            }
        });

        VBox controls = createControlPanel();
        updatePhysics(0);
        
        BorderPane root = new BorderPane();
        root.setCenter(canvasContainer);
        root.setRight(controls);
        root.setStyle("-fx-background-color: #020205;");

        this.scene = new Scene(root, 1280, 720);

        timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastTime < 0) {
                    lastTime = now;
                    return;
                }
                
                double deltaSeconds = (now - lastTime) / 1_000_000_000.0;
                lastTime = now;

                if (deltaSeconds > 0.1) deltaSeconds = 0.016; 

                if (!isPaused) {
                    updatePhysics(deltaSeconds * 60.0 * timeScale);
                }

                double cameraLerp = 1.0 - Math.exp(-8.0 * deltaSeconds);
                double rsLerp = 1.0 - Math.exp(-4.0 * deltaSeconds);
                
                double targetRs = getRsPixels();
                if (visualRsPx < 0) visualRsPx = targetRs;
                visualRsPx += (targetRs - visualRsPx) * rsLerp; 

                double dTheta = targetViewTheta - viewTheta;
                dTheta = (dTheta + 540) % 360 - 180;
                viewTheta += dTheta * cameraLerp;
                viewPhi += (targetViewPhi - viewPhi) * cameraLerp;
                
                viewOffsetX += (targetViewOffsetX - viewOffsetX) * cameraLerp;
                viewOffsetY += (targetViewOffsetY - viewOffsetY) * cameraLerp;

                draw(gc);
                frameCount++;
            }
        };
        timer.start();
    }

    private void draw(GraphicsContext gc) {
        gc.setFill(Color.web("#020205"));
        gc.fillRect(0, 0, canvasWidth, canvasHeight);

        // Render Group 5: Stars
        drawStars(gc);

        gc.save();
        gc.translate(viewOffsetX, viewOffsetY);

        // Render Group 1: SpaceTime Grid
        drawSpacetimeGrid(gc);

        // Render Group 3: Black Hole
        drawBlackHole(gc);

        // Render Group 4: Particles
        drawParticles(gc);

        gc.restore();
    }

    public Scene getScene() {
        return scene;
    }
}