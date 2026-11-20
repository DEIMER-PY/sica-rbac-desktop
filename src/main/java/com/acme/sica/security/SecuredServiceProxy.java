package com.acme.sica.security;

import com.acme.sica.model.Identificable;
import com.acme.sica.service.AuditLogger;
import com.acme.sica.util.Json;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.Proxy;

/**
 * Patrón Proxy (proxy dinámico de Java) aplicado a la CAPA DE SERVICIO.
 * <ol>
 *   <li>Antes de ejecutar: si el método tiene {@link RequiresPermission}, verifica el permiso contra la BD.</li>
 *   <li>Ejecuta el servicio real.</li>
 *   <li>Solo si terminó con éxito y tiene {@link Audited}: inserta el registro en {@code bitacora_auditoria}.</li>
 * </ol>
 * Así ningún servicio repite código de seguridad ni de auditoría (SRP / OCP) y es imposible olvidarlo.
 */
public final class SecuredServiceProxy implements InvocationHandler {

    private final Object target;
    private final AuthorizationGuard guard;
    private final AuditLogger audit;

    private SecuredServiceProxy(Object target, AuthorizationGuard guard, AuditLogger audit) {
        this.target = target;
        this.guard = guard;
        this.audit = audit;
    }

    @SuppressWarnings("unchecked")
    public static <T> T wrap(Class<T> serviceInterface, T target, AuthorizationGuard guard, AuditLogger audit) {
        return (T) Proxy.newProxyInstance(serviceInterface.getClassLoader(), new Class<?>[]{serviceInterface},
                new SecuredServiceProxy(target, guard, audit));
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        RequiresPermission rp = method.getAnnotation(RequiresPermission.class);
        if (rp != null) {
            guard.check(rp.value());
        }
        Object result;
        try {
            result = method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
        Audited audited = method.getAnnotation(Audited.class);
        if (audited != null) {
            audit.registrar(audited.accion(), audited.tabla(), registroAfectado(result, args), detalles(method, args));
        }
        return result;
    }

    static Integer registroAfectado(Object result, Object[] args) {
        if (result instanceof Identificable i) {
            return i.id();
        }
        if (args != null && args.length > 0) {
            if (args[0] instanceof Integer id) {
                return id;
            }
            if (args[0] instanceof Identificable i) {
                return i.id();
            }
        }
        return null;
    }

    static String detalles(Method method, Object[] args) {
        Json json = Json.obj().put("operacion", method.getName());
        Parameter[] params = method.getParameters();
        for (int i = 0; args != null && i < args.length; i++) {
            String name = params[i].getName();
            boolean sensible = name.toLowerCase().contains("password") || name.toLowerCase().contains("clave");
            json.put(name, sensible ? "***" : args[i]);
        }
        return json.toString();
    }
}
