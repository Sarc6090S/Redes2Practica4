package backend;

import java.net.URI;

// Valida y normaliza una URL antes de hacer la petición.
// Solo acepta http; si no hay protocolo se asume http; si es otro se rechaza.
public class ValidadorURL {

    public final String urlCompleta;
    public final String host;
    public final int puerto;
    public final String ruta;

    private ValidadorURL(String urlCompleta, String host, int puerto, String ruta) {
        this.urlCompleta = urlCompleta;
        this.host = host;
        this.puerto = puerto;
        this.ruta = ruta;
    }

    public static ValidadorURL validar(String entrada) throws IllegalArgumentException {
        if (entrada == null || entrada.isBlank()) {
            throw new IllegalArgumentException("URL vacía");
        }

        String url = entrada.trim();

        // Deducir protocolo
        if (url.contains("://")) {
            String proto = url.substring(0, url.indexOf("://")).toLowerCase();
            if (!proto.equals("http")) {
                throw new IllegalArgumentException("Protocolo no soportado: " + proto + " (solo http)");
            }
        } else {
            url = "http://" + url;
        }

        URI uri;
        try {
            uri = new URI(url);
        } catch (Exception e) {
            throw new IllegalArgumentException("URL mal formada: " + entrada);
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("No se puede deducir el host de: " + entrada);
        }

        int puerto = uri.getPort() == -1 ? 80 : uri.getPort();

        String ruta = uri.getRawPath();
        if (ruta == null || ruta.isEmpty()) ruta = "/";
        if (uri.getRawQuery() != null) ruta += "?" + uri.getRawQuery();

        String reconstruida = "http://" + host + (puerto == 80 ? "" : ":" + puerto) + ruta;
        return new ValidadorURL(reconstruida, host, puerto, ruta);
    }

    @Override
    public String toString() {
        return urlCompleta;
    }
}
