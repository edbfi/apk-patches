// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.web.previews;

import java.io.IOException;
import java.net.InetAddress;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The hosts and addresses a website preview may reach: public ones on the internet, never the phone itself, its
 * network, a carrier's, or one kept for documentation, benchmarks or transition. Each edition looks names up and
 * connects; this only judges what they name and answer.
 */
public final class PublicAddress {
    private static final Pattern DIGITS_AND_DOTS = Pattern.compile("[0-9.]+");
    // Special-use names (RFC 6761, 6762, 7686, 8375, 9476) and names private networks use: never on the internet.
    private static final String[] LOCAL_SUFFIXES = {"localhost", "local", "internal", "lan", "home.arpa", "test", "invalid", "example", "onion", "alt"};

    /** Looks a name up: an edition's DNS, which may be the system's or DNS over HTTPS; a fake in tests. */
    public interface Resolver {
        List<InetAddress> lookup(String host) throws IOException;
    }

    private PublicAddress() {}

    /**
     * Whether the address is a public one on the internet. IPv4 refuses this network, private, loopback, CGNAT,
     * link-local, IETF protocol, documentation, 6to4 relay, benchmarking, multicast and reserved ranges. IPv6 allows
     * only global unicast (2000::/3) without Teredo and the other IETF protocol assignments, documentation, 6to4 and
     * 6bone; NAT64's well-known prefix (64:ff9b::/96) leads to the IPv4 address it holds, which must be public. A
     * device with a global address looks public, even on the phone's own network; https and certificate checks keep a
     * preview from sending it a request.
     */
    public static boolean isPublic(InetAddress address) {
        if (address == null) return false;
        byte[] bytes = address.getAddress();
        if (bytes.length == 4) return isPublicIpv4(bytes, 0);
        if (bytes.length != 16) return false;
        int first = bytes[0] & 0xff;
        int second = bytes[1] & 0xff;
        int third = bytes[2] & 0xff;
        int fourth = bytes[3] & 0xff;
        if (first == 0 && second == 0x64 && third == 0xff && fourth == 0x9b && allZero(bytes, 4, 12)) {
            return isPublicIpv4(bytes, 12);
        }
        // Global unicast only: this leaves out IPv4-mapped and -compatible addresses, unique local, link-local,
        // multicast and local-use NAT64 (64:ff9b:1::/48).
        if ((first & 0xe0) != 0x20) return false;
        return !(first == 0x20 && second == 0x02) // 6to4 2002::/16
                && !(first == 0x20 && second == 0x01 && third <= 0x01) // IETF protocol assignments 2001::/23, Teredo
                && !(first == 0x20 && second == 0x01 && third == 0x0d && fourth == 0xb8) // documentation 2001:db8::/32
                && !(first == 0x3f && second == 0xfe) // 6bone 3ffe::/16
                && !(first == 0x3f && second == 0xff && third < 0x10); // documentation 3fff::/20
    }

    /**
     * Refuses a host before anything connects to it: Sync's, which previews never contact; a name on no public
     * network (one label, or a special-use domain such as {@code .local} or {@code .lan}); and an address that isn't
     * public. {@code host} is canonical, as OkHttp gives it. OkHttp takes any host of digits and dots as an address
     * and never looks it up, so one that isn't a plain dotted quad is refused. A name's addresses are checked by
     * {@link #lookUp}.
     */
    public static void checkHost(String host) throws Refused {
        if (host == null || host.isEmpty()) throw new Refused("No host");
        if (onDomain(host, "syncforreddit.com")) throw new Refused("Sync's server: " + host);
        InetAddress address;
        if (DIGITS_AND_DOTS.matcher(host).matches()) {
            address = ipv4(host);
            if (address == null) throw new Refused("Not a plain address: " + host);
        } else if (host.indexOf(':') >= 0) {
            try {
                // A literal: Java never looks up a host with a ':'.
                address = InetAddress.getByName(host);
            } catch (IOException error) {
                throw new Refused("Not an address: " + host, error);
            }
        } else {
            String name = name(host);
            if (name.isEmpty() || name.indexOf('.') < 0) throw new Refused("Not a public name: " + host);
            for (String suffix : LOCAL_SUFFIXES) {
                if (onDomain(name, suffix)) throw new Refused("Not a public name: " + host);
            }
            return;
        }
        if (!isPublic(address)) throw new Refused("Not a public address: " + host);
    }

    /**
     * A name's addresses from the resolver, refused unless {@link #checkHost} allows the name and every address is
     * public: a client may connect to any of them. The resolver's own failures pass through.
     */
    public static List<InetAddress> lookUp(String host, Resolver resolver) throws IOException {
        checkHost(host);
        List<InetAddress> addresses = resolver.lookup(host);
        if (!allPublic(addresses)) throw new Refused("Not a public address: " + host + " " + addresses);
        return addresses;
    }

    /** Whether there are addresses and every one is public. */
    public static boolean allPublic(List<InetAddress> addresses) {
        if (addresses == null || addresses.isEmpty()) return false;
        for (InetAddress address : addresses) {
            if (!isPublic(address)) return false;
        }
        return true;
    }

    /** Whether the host is the domain or under it, ignoring case and a trailing dot. */
    public static boolean onDomain(String host, String domain) {
        if (host == null) return false;
        String name = name(host);
        return name.equals(domain) || name.endsWith("." + domain);
    }

    private static String name(String host) {
        String name = host.toLowerCase(Locale.ROOT);
        return name.endsWith(".") ? name.substring(0, name.length() - 1) : name;
    }

    /** The dotted quad as an address, or null unless it is one: four numbers up to 255. */
    private static InetAddress ipv4(String host) {
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) return null;
        byte[] bytes = new byte[4];
        for (int i = 0; i < 4; i++) {
            // A leading zero may make it octal (012 is 10) to the system's parser.
            if (parts[i].isEmpty() || parts[i].length() > 3 || (parts[i].length() > 1 && parts[i].charAt(0) == '0')) return null;
            int part = Integer.parseInt(parts[i]);
            if (part > 255) return null;
            bytes[i] = (byte) part;
        }
        try {
            return InetAddress.getByAddress(bytes);
        } catch (IOException error) {
            return null;
        }
    }

    private static boolean isPublicIpv4(byte[] bytes, int at) {
        int a = bytes[at] & 0xff;
        int b = bytes[at + 1] & 0xff;
        int c = bytes[at + 2] & 0xff;
        return !(a == 0 || a == 10 || a == 127 || a >= 224 // this network, private, loopback, multicast and reserved
                || (a == 100 && b >= 64 && b <= 127) // CGNAT
                || (a == 169 && b == 254) // link-local
                || (a == 172 && b >= 16 && b <= 31) // private
                || (a == 192 && b == 168) // private
                || (a == 192 && b == 0 && (c == 0 || c == 2)) // IETF protocol assignments, documentation
                || (a == 192 && b == 88 && c == 99) // 6to4 relay anycast
                || (a == 198 && (b == 18 || b == 19)) // benchmarking
                || (a == 198 && b == 51 && c == 100) // documentation
                || (a == 203 && b == 0 && c == 113)); // documentation
    }

    private static boolean allZero(byte[] bytes, int from, int to) {
        for (int i = from; i < to; i++) {
            if (bytes[i] != 0) return false;
        }
        return true;
    }
}
