package backend;

import java.io.*;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;

// Realiza UNA petición HTTP/1.1 sobre un socket TCP puro.
// Maneja códigos 2XX, 3XX (con redirección automática), 4XX y 5XX.
public class PeticionHTTP {

    private static final int MAX_REDIRECCIONES = 10;
    private static final int TIMEOUT_MS = 15000;

    // Respuesta agrupa todo lo que vuelve del servidor.
    public static class Respuesta {
        public int codigo;
        public String mensaje;
        public String contentType;
        public long contentLength;
        public byte[] cuerpo;
        public String urlFinal;
    }

    public static Respuesta solicitar(String url) throws IOException {
        return solicitar(url, 0);
    }

    private static Respuesta solicitar(String url, int redirecciones) throws IOException {
        if (redirecciones > MAX_REDIRECCIONES) {
            throw new IOException("Demasiadas redirecciones");
        }

        ValidadorURL v = ValidadorURL.validar(url);
        log("PETICIÓN", "GET " + v.ruta + " HTTP/1.1  →  " + v.host + ":" + v.puerto);

        try (Socket socket = new Socket(v.host, v.puerto)) {
            socket.setSoTimeout(TIMEOUT_MS);

            // Construir y enviar la petición
            StringBuilder peticion = new StringBuilder();
            peticion.append("GET ").append(v.ruta).append(" HTTP/1.1\r\n");
            peticion.append("Host: ").append(v.host).append("\r\n");
            peticion.append("Connection: close\r\n");
            peticion.append("User-Agent: Mozilla/5.0 (Chrome/107.0.0.0) Redes2Practica4/1.0\r\n");
            peticion.append("Accept: text/html,application/xhtml+xml,application/xml,image/*,*/*\r\n");
            peticion.append("\r\n");

            OutputStream out = socket.getOutputStream();
            out.write(peticion.toString().getBytes("UTF-8"));
            out.flush();

            // Leer respuesta
            InputStream in = socket.getInputStream();
            Respuesta r = new Respuesta();
            r.urlFinal = v.urlCompleta;

            // Línea de estado: "HTTP/1.1 200 OK"
            String estado = leerLinea(in);
            if (estado == null) throw new IOException("Sin respuesta del servidor");
            String[] partes = estado.split("\\s+", 3);
            if (partes.length < 2) throw new IOException("Línea de estado inválida: " + estado);
            r.codigo = Integer.parseInt(partes[1]);
            r.mensaje = partes.length > 2 ? partes[2] : "";

            // Cabeceras
            Map<String, String> headers = new HashMap<>();
            String linea;
            while ((linea = leerLinea(in)) != null && !linea.isEmpty()) {
                int dospuntos = linea.indexOf(':');
                if (dospuntos > 0) {
                    String clave = linea.substring(0, dospuntos).trim().toLowerCase();
                    String valor = linea.substring(dospuntos + 1).trim();
                    headers.put(clave, valor);
                }
            }
            r.contentType = headers.getOrDefault("content-type", "application/octet-stream");
            try {
                r.contentLength = Long.parseLong(headers.getOrDefault("content-length", "-1"));
            } catch (NumberFormatException e) {
                r.contentLength = -1;
            }

            log("RESPUESTA", r.codigo + " " + r.mensaje + "  •  " + r.contentType
                    + (r.contentLength >= 0 ? "  •  " + r.contentLength + " bytes" : ""));

            // Redirecciones 3XX
            if (r.codigo >= 300 && r.codigo < 400) {
                String location = headers.get("location");
                if (location == null) throw new IOException("Redirección sin Location");
                String destino = location.startsWith("http") ? location
                        : "http://" + v.host + (location.startsWith("/") ? location : "/" + location);
                log("REDIR", "→ " + destino);
                return solicitar(destino, redirecciones + 1);
            }

            // Errores 4XX y 5XX: lanzamos pero seguimos vivos
            if (r.codigo >= 400) {
                throw new IOException("HTTP " + r.codigo + " " + r.mensaje);
            }

            // Leer el cuerpo
            ByteArrayOutputStream bodyBuffer = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int leidos;
            if (r.contentLength >= 0) {
                long faltan = r.contentLength;
                while (faltan > 0 && (leidos = in.read(buffer, 0,
                        (int) Math.min(buffer.length, faltan))) != -1) {
                    bodyBuffer.write(buffer, 0, leidos);
                    faltan -= leidos;
                }
            } else {
                while ((leidos = in.read(buffer)) != -1) {
                    bodyBuffer.write(buffer, 0, leidos);
                }
            }
            r.cuerpo = bodyBuffer.toByteArray();
            return r;
        }
    }

    // Lee una línea terminada en \r\n del stream
    private static String leerLinea(InputStream in) throws IOException {
        ByteArrayOutputStream bs = new ByteArrayOutputStream();
        int b, prev = -1;
        while ((b = in.read()) != -1) {
            if (prev == '\r' && b == '\n') {
                byte[] data = bs.toByteArray();
                return new String(data, 0, data.length - 1, "UTF-8");
            }
            bs.write(b);
            prev = b;
        }
        return bs.size() == 0 ? null : bs.toString("UTF-8");
    }

    private static void log(String etiqueta, String msg) {
        System.out.println("  [" + etiqueta + "] " + msg);
    }
}
