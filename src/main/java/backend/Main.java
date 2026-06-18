package backend;

import java.net.URI;
import java.util.Scanner;

public class Main {

    private static final int HILOS_POOL = 5;
    private static final int MAX_PROFUNDIDAD = 2;
    private static final String CARPETA = "descargas";

    public static void main(String[] args) {


        String urlEntrada;
        System.out.print("URL a descargar: ");
        Scanner sc = new Scanner(System.in);
        urlEntrada = sc.nextLine();


        // Validar antes de cualquier conexión
        ValidadorURL v;
        try {
            v = ValidadorURL.validar(urlEntrada);
            System.out.println("\nURL validada:  " + v.urlCompleta);
            System.out.println("Host:          " + v.host);
            System.out.println("Puerto:        " + v.puerto);
            System.out.println("Ruta inicial:  " + v.ruta);
            System.out.println("Carpeta:       " + CARPETA + "/" + v.host);
            System.out.println();
        } catch (IllegalArgumentException e) {
            System.err.println("✗ " + e.getMessage());
            System.exit(1);
            return;
        }

        DescargadorRecursivo d = new DescargadorRecursivo(
                HILOS_POOL, MAX_PROFUNDIDAD, CARPETA, v.host);
        d.iniciar(v.urlCompleta);
    }

    private static void banner() {
        System.out.println("═══════════════════════════════════════════════════════════");
        System.out.println("   PRÁCTICA 4 — Descargador HTTP recursivo");
        System.out.println("   Sockets TCP puros • Pool de hilos • Estilo wget");
        System.out.println("═══════════════════════════════════════════════════════════\n");
    }
}
