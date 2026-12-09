package com.sgra.academico;

import java.util.List;
import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Adaptador sintético que representa el SGA únicamente en el perfil de
 * demostración.
 */
@Component
@Profile("poc")
class OrigenAcademicoDemo {
    record Periodo(long id, String nombre, boolean vigente) {
    }

    record Asignatura(long id, String nombre) {
    }

    record Persona(long id, String nombres, String apellidos) {
    }

    record Contexto(Asignatura asignatura, Periodo periodo, String curso, String paralelo) {
    }

    record Matricula(long estudianteId, Contexto contexto, boolean vigente) {
    }

    record Asignacion(Persona docente, Contexto contexto, boolean vigente) {
    }

    private final Periodo vigente = new Periodo(701, "Período sintético vigente", true);
    private final Periodo anterior = new Periodo(700, "Período sintético anterior", false);
    private final Contexto algoritmos = contexto(15, "Algoritmos (demo)", vigente);
    private final Contexto redes = contexto(16, "Redes sin docente (demo)", vigente);
    private final Contexto bases = contexto(17, "Bases de datos (demo)", vigente);
    private final Contexto anteriorAlgoritmos = contexto(15, "Algoritmos (demo)", anterior);
    private final List<Matricula> matriculas = List.of(
            new Matricula(501, algoritmos, true), new Matricula(501, redes, true),
            new Matricula(501, anteriorAlgoritmos, false),
            new Matricula(502, algoritmos, true), new Matricula(502, bases, true));

    List<Periodo> periodos() {
        return List.of(vigente, anterior);
    }

    boolean existeEstudianteYPeriodo(long estudiante, long periodo) {
        return (estudiante == 501 || estudiante == 502)
                && periodos().stream().anyMatch(item -> item.id() == periodo);
    }

    List<Matricula> matriculas(long estudiante, long periodo) {
        return matriculas.stream()
                .filter(item -> item.estudianteId() == estudiante && item.contexto().periodo().id() == periodo)
                .toList();
    }

    Optional<Asignacion> asignacion(Contexto contexto) {
        if (!contexto.equals(algoritmos) && !contexto.equals(bases)) {
            return Optional.empty();
        }
        return Optional.of(new Asignacion(new Persona(601, "Docente", "Sintético"), contexto, true));
    }

    private Contexto contexto(long id, String nombre, Periodo periodo) {
        return new Contexto(new Asignatura(id, nombre), periodo, "7", "A");
    }
}
