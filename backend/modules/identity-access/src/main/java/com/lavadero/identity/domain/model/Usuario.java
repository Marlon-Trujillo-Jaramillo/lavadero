package com.lavadero.identity.domain.model;

import com.lavadero.shared.domain.AggregateRoot;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Aggregate root de identidad. {@code tenantId} es nullable: SOLO es nulo para usuarios con rol
 * {@link Rol#SUPER_ADMIN} (cuentas de plataforma, sin negocio asociado). Ver comentario de diseño
 * en V2__identity_access.sql sobre cómo esto interactúa con RLS.
 */
public class Usuario extends AggregateRoot<UUID> {

  private final UUID tenantId;
  private final String email;
  private String nombre;
  private String passwordHash;
  private Set<Rol> roles;
  private boolean mfaEnabled;
  private UsuarioEstado estado;
  private UUID sucursalId;
  private TelefonoCelular telefono;
  private boolean aceptaWhatsapp;
  private Instant aceptaWhatsappEn;

  /** Usuario sin celular ni consentimiento de WhatsApp (el caso de todo el que no es cliente). */
  public Usuario(
      UUID id,
      UUID tenantId,
      String email,
      String nombre,
      String passwordHash,
      Set<Rol> roles,
      boolean mfaEnabled,
      UsuarioEstado estado,
      UUID sucursalId) {
    this(
        id,
        tenantId,
        email,
        nombre,
        passwordHash,
        roles,
        mfaEnabled,
        estado,
        sucursalId,
        null,
        false,
        null);
  }

  public Usuario(
      UUID id,
      UUID tenantId,
      String email,
      String nombre,
      String passwordHash,
      Set<Rol> roles,
      boolean mfaEnabled,
      UsuarioEstado estado,
      UUID sucursalId,
      TelefonoCelular telefono,
      boolean aceptaWhatsapp,
      Instant aceptaWhatsappEn) {
    super(id);
    this.email = requireEmail(email);
    this.nombre = nombre;
    this.passwordHash = Objects.requireNonNull(passwordHash);
    this.roles = EnumSet.copyOf(requireRolesNoVacios(roles));
    this.mfaEnabled = mfaEnabled;
    this.estado = Objects.requireNonNull(estado);
    this.sucursalId = sucursalId;
    this.telefono = telefono;
    this.aceptaWhatsapp = aceptaWhatsapp;
    this.aceptaWhatsappEn = aceptaWhatsappEn;

    boolean esSuperAdmin = this.roles.contains(Rol.SUPER_ADMIN);
    if (esSuperAdmin && tenantId != null) {
      throw new IllegalArgumentException("Un SUPER_ADMIN no puede tener tenantId");
    }
    if (!esSuperAdmin && tenantId == null) {
      throw new IllegalArgumentException("Solo un SUPER_ADMIN puede tener tenantId nulo");
    }
    this.tenantId = tenantId;
  }

  public static Usuario cliente(UUID tenantId, String email, String nombre, String passwordHash) {
    return new Usuario(
        UUID.randomUUID(),
        Objects.requireNonNull(tenantId),
        email,
        nombre,
        passwordHash,
        EnumSet.of(Rol.CLIENTE),
        false,
        UsuarioEstado.ACTIVO,
        null);
  }

  /**
   * Primer usuario de un tenant recién creado en el onboarding self-service (ver {@code
   * OnboardingTenantUseCase}) — dueño de la cuenta, sin sucursal fija.
   */
  public static Usuario adminTenant(
      UUID tenantId, String email, String nombre, String passwordHash) {
    return new Usuario(
        UUID.randomUUID(),
        Objects.requireNonNull(tenantId),
        email,
        nombre,
        passwordHash,
        EnumSet.of(Rol.ADMIN_TENANT),
        false,
        UsuarioEstado.ACTIVO,
        null);
  }

  /** Alta de un miembro del staff por un admin del tenant (ver {@code CrearEmpleadoUseCase}). */
  public static Usuario empleado(
      UUID tenantId, String email, String nombre, String passwordHash, UUID sucursalId) {
    return new Usuario(
        UUID.randomUUID(),
        Objects.requireNonNull(tenantId),
        email,
        nombre,
        passwordHash,
        EnumSet.of(Rol.EMPLEADO),
        false,
        UsuarioEstado.ACTIVO,
        sucursalId);
  }

  private static String requireEmail(String email) {
    if (email == null || !email.contains("@")) {
      throw new IllegalArgumentException("email inválido");
    }
    return email.toLowerCase();
  }

  private static Set<Rol> requireRolesNoVacios(Set<Rol> roles) {
    if (roles == null || roles.isEmpty()) {
      throw new IllegalArgumentException("un usuario debe tener al menos un rol");
    }
    return roles;
  }

  public boolean tieneRol(Rol rol) {
    return roles.contains(rol);
  }

  public boolean estaActivo() {
    return estado == UsuarioEstado.ACTIVO;
  }

  public void bloquear() {
    this.estado = UsuarioEstado.BLOQUEADO;
  }

  /**
   * Actualiza el celular y el consentimiento para avisos por WhatsApp (spec 015). Un celular vacío
   * lo borra. Aceptar exige un celular válido. La fecha del consentimiento se sella al aceptar, o
   * al cambiar de número estando aceptado (el consentimiento era para el número anterior); se
   * conserva si nada de eso cambia y se limpia al retirarlo. El celular se conserva al retirar el
   * consentimiento: es un dato de contacto del cliente, no de los avisos.
   */
  public void actualizarContacto(String telefonoCrudo, boolean aceptaWhatsapp, Instant ahora) {
    Objects.requireNonNull(ahora);
    TelefonoCelular nuevo =
        telefonoCrudo == null || telefonoCrudo.isBlank() ? null : TelefonoCelular.de(telefonoCrudo);
    if (aceptaWhatsapp && nuevo == null) {
      throw new IllegalArgumentException(
          "Indica tu celular para recibir avisos de tu reserva por WhatsApp");
    }
    boolean yaAceptadoConEsteNumero = this.aceptaWhatsapp && Objects.equals(this.telefono, nuevo);
    if (!aceptaWhatsapp) {
      this.aceptaWhatsappEn = null;
    } else if (!yaAceptadoConEsteNumero) {
      this.aceptaWhatsappEn = ahora;
    }
    this.telefono = nuevo;
    this.aceptaWhatsapp = aceptaWhatsapp;
  }

  public Optional<TelefonoCelular> getTelefono() {
    return Optional.ofNullable(telefono);
  }

  public boolean isAceptaWhatsapp() {
    return aceptaWhatsapp;
  }

  public Optional<Instant> getAceptaWhatsappEn() {
    return Optional.ofNullable(aceptaWhatsappEn);
  }

  public Optional<UUID> getTenantId() {
    return Optional.ofNullable(tenantId);
  }

  public String getEmail() {
    return email;
  }

  public String getNombre() {
    return nombre;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public Set<Rol> getRoles() {
    return Set.copyOf(roles);
  }

  public boolean isMfaEnabled() {
    return mfaEnabled;
  }

  public UsuarioEstado getEstado() {
    return estado;
  }

  public Optional<UUID> getSucursalId() {
    return Optional.ofNullable(sucursalId);
  }
}
