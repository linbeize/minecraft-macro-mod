package de.linbei.macro.feature;

import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;

/**
 * Vanilla asks for the host name of every server address. When only the IP is known, Java then
 * does a reverse DNS lookup, which can take seconds. Giving the address its own IP as name avoids
 * that. Same idea as Fast IP Ping (LGPL-3.0, by Fallen_Breath); own implementation.
 */
public final class FastIpPing {
    private FastIpPing() {}

    public static ResolvedServerAddress named(ResolvedServerAddress resolved) {
        if (!Feature.FAST_IP_PING.on()) return resolved;
        InetSocketAddress named = named(resolved.asInetSocketAddress());
        return named == null ? resolved : ResolvedServerAddress.from(named);
    }

    /** The same address with its IP as host name, or null if it already has a name. */
    static InetSocketAddress named(InetSocketAddress socket) {
        InetAddress ip = socket.getAddress();
        // toString() is "name/ip" and does not trigger a lookup, unlike getHostName().
        if (ip == null || !ip.toString().startsWith("/")) return null;
        try {
            return new InetSocketAddress(InetAddress.getByAddress(ip.getHostAddress(), ip.getAddress()), socket.getPort());
        } catch (UnknownHostException e) {
            return null;
        }
    }
}
