package com.parking.desktop.util;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;

/** Local bundled photos, shown cover-cropped so they scale with the window
 *  and never force the layout wider than the viewport. */
public final class Photos {
    private Photos() {}

    public static Image load(String resourcePath) {
        var url = Photos.class.getResource(resourcePath);
        return url == null ? null : new Image(url.toExternalForm());
    }

    /** Banner photo: fills the container width at a fixed height, center-cropped. */
    public static void coverBanner(ImageView view, Region container, double height) {
        view.setPreserveRatio(false);
        view.setSmooth(true);
        view.setFitHeight(height);
        // Bind (not just listen): an unbound ImageView reports the photo's
        // natural width (1600px) as its preferred/min width, which forces
        // the whole page wider than the viewport and clips cards at right.
        view.fitWidthProperty().bind(container.widthProperty());
        container.setMinWidth(0);
        container.setMinHeight(height);
        container.setPrefHeight(height);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(32); clip.setArcHeight(32);
        clip.widthProperty().bind(container.widthProperty());
        clip.heightProperty().bind(container.heightProperty());
        container.setClip(clip);
        Runnable update = () -> {
            double w = container.getWidth();
            if (w <= 0 || view.getImage() == null) return;
            crop(view, w, height);
        };
        container.widthProperty().addListener((o, a, b) -> update.run());
        update.run();
    }

    /** Fixed-size photo card image, center-cropped to the card box. */
    public static void coverCard(ImageView view, double width, double height) {
        view.setPreserveRatio(false);
        view.setSmooth(true);
        view.setFitWidth(width);
        view.setFitHeight(height);
        Rectangle clip = new Rectangle(width, height);
        clip.setArcWidth(20); clip.setArcHeight(20);
        view.setClip(clip);
        if (view.getImage() != null) crop(view, width, height);
    }

    private static void crop(ImageView view, double targetW, double targetH) {
        Image img = view.getImage();
        double iw = img.getWidth(), ih = img.getHeight();
        if (iw <= 0 || ih <= 0 || targetW <= 0 || targetH <= 0) return;
        double targetRatio = targetW / targetH;
        double w = iw, h = iw / targetRatio;
        if (h > ih) { h = ih; w = ih * targetRatio; }
        view.setViewport(new Rectangle2D((iw - w) / 2, (ih - h) / 2, w, h));
    }
}
