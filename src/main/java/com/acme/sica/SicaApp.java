package com.acme.sica;

import com.acme.sica.config.AppContext;
import com.acme.sica.config.DataSourceProvider;
import com.acme.sica.view.Navigator;
import com.acme.sica.view.Theme;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

public class SicaApp extends Application {

    private static final Logger log = LoggerFactory.getLogger(SicaApp.class);
    private AppContext context;

    @Override
    public void start(Stage stage) {
        Theme.applyInitial();
        context = new AppContext(DataSourceProvider.get());
        context.eventPoller().start();

        stage.setTitle("SICA · Control de Acceso Zona Acme");
        stage.getIcons().add(new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/sica-icon.png"))));
        stage.setMinWidth(1100);
        stage.setMinHeight(700);

        Navigator navigator = new Navigator(stage, context);
        navigator.showLogin();
        stage.show();
    }

    @Override
    public void stop() {
        log.info("Cerrando SICA");
        if (context != null) {
            if (context.session().session().isPresent()) {
                context.authService().logout();
            }
            context.eventPoller().close();
        }
        DataSourceProvider.shutdown();
        Platform.exit();
    }
}
