package backend;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.io.File;
import java.io.FileOutputStream;
import java.net.URI;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

// Orquesta la descarga recursiva. Usa un pool fijo de hilos para los recursos
// del HTML (img, css, js) y los enlaces de hipertexto en la misma ventana de
// trabajo. Lleva un set sincronizado de URLs visitadas para evitar reprocesar
// o sobrescribir archivos ya guardados.
public class DescargadorRecursivo {

    private final ExecutorService pool;
    private final Set<String> visitadas = Collections.synchronizedSet(new HashSet<>());
    private final int maxProfundidad;
    private final String carpetaSalida;
    private final String hostBase;

    private int archivosDescargados = 0;
    private long bytesDescargados = 0;

    public DescargadorRecursivo(int hilos, int maxProfundidad, String carpetaSalida, String hostBase) {
        this.pool = Executors.newFixedThreadPool(hilos);
        this.maxProfundidad = maxProfundidad;
        this.carpetaSalida = carpetaSalida;
        this.hostBase = hostBase;
        // Cargar URLs previamente descargadas del archivo de historial
        File hist = new File(carpetaSalida + "/visitadas.txt");
        if (hist.exists()) {
            try {
                visitadas.addAll(Files.readAllLines(Paths.get(hist.getPath())));
                System.out.println("Historial cargado: " + visitadas.size() + " URLs previamente descargadas\n");
            } catch (Exception e) {
                System.err.println("No se pudo leer historial: " + e.getMessage());
            }
        }
    }

    public void iniciar(String urlInicial) {
        long t0 = System.currentTimeMillis();
        System.out.println("Pool con " + ((ThreadPoolExecutor) pool).getMaximumPoolSize() + " hilos\n");

        descargar(urlInicial, 0);

        // Esperar a que el pool se vacíe (los hilos siguen agregando trabajo dinámicamente)
        try {
            ThreadPoolExecutor tpe = (ThreadPoolExecutor) pool;
            int estable = 0;
            while (estable < 3) {
                if (tpe.getActiveCount() == 0 && tpe.getQueue().isEmpty()) estable++;
                else estable = 0;
                Thread.sleep(300);
            }
            pool.shutdown();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            pool.shutdownNow();
        }

        long ms = System.currentTimeMillis() - t0;
        System.out.println("\n═══════════════════════════════════════");
        System.out.printf("  Archivos descargados: %d%n", archivosDescargados);
        System.out.printf("  Bytes totales:        %.2f KB%n", bytesDescargados / 1024.0);
        System.out.printf("  Tiempo total:         %.2f s%n", ms / 1000.0);
        System.out.println("═══════════════════════════════════════");
    }

    // Procesa una URL: descarga, guarda, y si es HTML extrae recursos y enlaces.
    private void descargar(String url, int profundidad) {
        if (profundidad > maxProfundidad) return;
        if (!visitadas.add(url)) return;

        try {
            PeticionHTTP.Respuesta r = PeticionHTTP.solicitar(url);

            // Si redirigió a otra URL, marcar también la final
            if (!r.urlFinal.equals(url) && !visitadas.add(r.urlFinal)) return;

            File destino = rutaDestino(r.urlFinal, r.contentType);

            try (FileOutputStream fos = new FileOutputStream(destino)) {
                fos.write(r.cuerpo);
            }
            synchronized (this) {
                archivosDescargados++;
                bytesDescargados += r.cuerpo.length;
            }
            // Persistir la URL en el archivo de historial
            try {
                Files.write(Paths.get(carpetaSalida + "/visitadas.txt"),
                        (r.urlFinal + System.lineSeparator()).getBytes(),
                        java.nio.file.StandardOpenOption.CREATE,
                        java.nio.file.StandardOpenOption.APPEND);
            } catch (Exception e) {
                System.err.println("No se pudo guardar en historial: " + e.getMessage());
            }
            System.out.println("  [GUARDADO] " + destino.getPath() + "  (" + r.cuerpo.length + " bytes)\n");

            // Si es HTML, encolar recursos incrustados y enlaces (mismo host)
            if (r.contentType != null && r.contentType.toLowerCase().contains("text/html")) {
                String html = new String(r.cuerpo, "UTF-8");
                List<String> recursos = AnalizadorHTML.extraerRecursos(html, r.urlFinal);
                List<String> enlaces = AnalizadorHTML.extraerEnlaces(html, r.urlFinal);

                System.out.println("  [HTML] " + recursos.size() + " recursos, " + enlaces.size() + " enlaces\n");

                for (String rec : recursos) {
                    if (AnalizadorHTML.mismoHost(url, rec))
                        pool.submit(() -> descargar(rec, profundidad));
                }
                for (String enl : enlaces) {
                    if (AnalizadorHTML.mismoHost(url, enl)) {
                        final int np = profundidad + 1;
                        pool.submit(() -> descargar(enl, np));
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("  [ERROR] " + url + " — " + e.getMessage() + "\n");
        }
    }

    // Recrea la ruta de la URL como carpetas físicas dentro de carpetaSalida/host/
    private File rutaDestino(String url, String contentType) throws Exception {
        URI uri = new URI(url);
        String host = uri.getHost();
        String ruta = uri.getRawPath();
        if (ruta == null || ruta.isEmpty()) ruta = "/";

        // Si termina en "/" es directorio → index.html
        if (ruta.endsWith("/")) ruta += "index.html";

        // Si no tiene extensión y es HTML, agregarle .html
        String nombre = ruta.substring(ruta.lastIndexOf('/') + 1);
        if (!nombre.contains(".") && contentType != null
                && contentType.toLowerCase().contains("text/html")) {
            ruta += ".html";
        }

        File destino = new File(carpetaSalida + "/" + host + ruta);
        File padre = destino.getParentFile();
        if (padre != null && !padre.exists()) padre.mkdirs();
        return destino;
    }
}
