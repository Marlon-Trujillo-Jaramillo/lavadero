package com.lavadero.assistant.domain.model;

/** Un documento con cuántos fragmentos tiene y cuántos esperan su vector (para la pantalla). */
public record ResumenDocumento(
    DocumentoConocimiento documento, int fragmentos, int fragmentosSinVector) {}
