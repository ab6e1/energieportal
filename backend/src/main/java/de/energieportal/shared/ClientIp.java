package de.energieportal.shared;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Client-IP für Protokoll und Anfragebegrenzung. Hinter einem Reverse-Proxy muss
 * server.forward-headers-strategy=native/framework gesetzt sein, damit getRemoteAddr die echte IP liefert.
 */
public final class ClientIp {
    private ClientIp() {}
    public static String of(HttpServletRequest r) { return r.getRemoteAddr(); }
}
