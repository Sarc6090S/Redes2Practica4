# Práctica 4 — Descargador HTTP recursivo

Cliente HTTP en Java que descarga archivos y sitios completos de manera recursiva, similar a `wget -r`, pero solo sobre el protocolo HTTP.

## Características

- Sockets TCP puros (sin frameworks HTTP).
- Construcción manual de peticiones HTTP/1.1.
- Parsing manual de la respuesta del servidor.
- Maneja códigos 2XX (éxito), 3XX (redirección automática), 4XX y 5XX.
- Validación de URL: rechaza protocolos distintos a `http`.
- Para HTML: extrae y descarga recursos incrustados (img, css, js) y enlaces (a href).
- Pool de hilos para descargar recursos en paralelo.
- Set sincronizado de URLs visitadas: nunca se descarga el mismo recurso dos veces.
- Recrea la estructura de carpetas del sitio bajo `descargas/<host>/`.

## Requisitos

- Java 17 o superior
- Maven 3.6+

## Compilación

```
mvn clean compile
```

## Ejecución

### Modo argumento:
```
mvn exec:java -Dexec.mainClass="backend.Main" -Dexec.args="http://example.com"
```

### Modo interactivo:
```
mvn exec:java -Dexec.mainClass="backend.Main"
```
Y escribe la URL cuando te la pida.

## Estructura

```
src/main/java/backend/
├── Main.java                  Punto de entrada en consola
├── ValidadorURL.java          Valida y normaliza la URL (solo http)
├── PeticionHTTP.java          Realiza UNA petición HTTP por socket TCP
├── AnalizadorHTML.java        Extrae recursos y enlaces de un HTML
└── DescargadorRecursivo.java  Coordina con pool de hilos y URLs visitadas
```

## Parámetros configurables (en Main.java)

```java
HILOS_POOL = 5;          // Tamaño del pool de hilos
MAX_PROFUNDIDAD = 2;     // Niveles de recursión para enlaces
CARPETA = "descargas";   // Carpeta de salida
```
