package com.acme.sica.service;

import com.acme.sica.model.Usuario;

public interface AuthService {

    /**
     * Autentica y abre la sesión. Registra en la bitácora tanto el éxito como el fallo.
     *
     * @throws com.acme.sica.exception.BusinessException con un mensaje genérico si las credenciales no son válidas
     */
    Usuario login(String email, String password);

    void logout();

    /** Comprueba la conectividad con el almacén de datos (no requiere sesión: se usa en la pantalla de login). */
    boolean baseDeDatosDisponible();
}
