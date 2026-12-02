package com.example.activity1;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class TelefonoUtils {

    // Numeros ficticios configurados en Firebase
    private static final Set<String> TELEFONOS_PRUEBA =
            new HashSet<>(Arrays.asList(
                    "+16505553433",
                    "+16505553434",
                    "+16505553435",
                    "+16505553436",
                    "+16505553437",
                    "+16505553438",
                    "+16505553439"
            ));

    private TelefonoUtils() {
    }

    // Obtener solamente los digitos
    public static String soloDigitos(String texto) {

        if (texto == null) {
            return "";
        }

        return texto.replaceAll("[^0-9]", "");
    }

    // Formato visual: XXX-XXX-XXXX
    public static String formatear(String texto) {

        String numero = soloDigitos(texto);

        if (numero.length() > 10) {
            numero = numero.substring(0, 10);
        }

        if (numero.length() <= 3) {
            return numero;
        }

        if (numero.length() <= 6) {

            return numero.substring(0, 3)
                    + "-"
                    + numero.substring(3);
        }

        return numero.substring(0, 3)
                + "-"
                + numero.substring(3, 6)
                + "-"
                + numero.substring(6);
    }

    // Convertir al formato internacional de Firebase
    public static String convertirE164(
            String prefijo,
            String texto
    ) {

        String numero = soloDigitos(texto);

        if (!"+52".equals(prefijo) &&
                !"+1".equals(prefijo)) {

            return "";
        }

        if (numero.length() != 10) {
            return "";
        }

        return prefijo + numero;
    }

    // Obtener el prefijo de un numero internacional
    public static String obtenerPrefijo(String telefono) {

        if (telefono == null) {
            return "";
        }

        if (telefono.matches("\\+52[0-9]{10}")) {
            return "+52";
        }

        if (telefono.matches("\\+1[0-9]{10}")) {
            return "+1";
        }

        return "";
    }

    // Obtener los diez digitos sin prefijo
    public static String obtenerNumeroNacional(
            String telefono
    ) {

        String prefijo = obtenerPrefijo(telefono);

        if (prefijo.isEmpty()) {
            return "";
        }

        return telefono.substring(prefijo.length());
    }

    // Formatear un numero para mostrarlo al usuario
    public static String mostrar(String telefono) {

        String prefijo = obtenerPrefijo(telefono);

        if (prefijo.isEmpty()) {
            return telefono == null ? "" : telefono;
        }

        return prefijo + " " +
                formatear(
                        obtenerNumeroNacional(telefono)
                );
    }

    // Comprobar si es un telefono ficticio permitido
    public static boolean esTelefonoPrueba(
            String telefono
    ) {

        return TELEFONOS_PRUEBA.contains(telefono);
    }
}