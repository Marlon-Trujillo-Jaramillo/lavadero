import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../../app/di/providers.dart';
import '../../../app/di/terminos_provider.dart';
import '../../auth/application/auth_controller.dart';
import '../../shared/user_display.dart';
import '../../shared/widgets/profile_menu_button.dart';
import '../booking/application/booking_controller.dart';
import '../client_navigation.dart';
import '../reservations/application/my_reservations_controller.dart';
import '../reservations/application/reservas_agrupadas.dart';
import '../widgets/proxima_reserva_hero.dart';
import '../widgets/servicio_card.dart';
import 'application/catalog_controller.dart';
import 'contenido_inicio.dart';

/// Inicio del cliente (spec 023): héroe a sangre con foto, su próxima reserva
/// (derivada de "Mis reservas"), los servicios como tarjetas con foto, una
/// escena que avanza con el scroll y la galería de trabajos. Tocar un servicio
/// abre "Reservar" con ese servicio ya elegido. Consume
/// `/api/v1/catalogo/servicios/activos` y `/api/v1/agenda/reservas/mias`.
class CatalogScreen extends ConsumerStatefulWidget {
  const CatalogScreen({super.key});

  @override
  ConsumerState<CatalogScreen> createState() => _CatalogScreenState();
}

class _CatalogScreenState extends ConsumerState<CatalogScreen> {
  final _servicios = GlobalKey();

  Future<void> _refrescar() => Future.wait([
    ref.read(catalogControllerProvider.notifier).cargar(),
    ref.read(myReservationsControllerProvider.notifier).cargar(),
    ref.refresh(profesionalesDelInicioProvider.future),
  ]);

  void _reservar(ServiceItem? servicio) {
    ref.read(servicioElegidoProvider.notifier).elegir(servicio);
    ref.read(clienteTabProvider.notifier).ir(ClienteTab.reservar);
  }

  void _reservarCon(String profesionalId) {
    ref.read(profesionalElegidoProvider.notifier).elegir(profesionalId);
    ref.read(clienteTabProvider.notifier).ir(ClienteTab.reservar);
  }

  void _verServicios() {
    final destino = _servicios.currentContext;
    if (destino == null) return;
    Scrollable.ensureVisible(
      destino,
      duration: MediaQuery.disableAnimationsOf(context)
          ? Duration.zero
          : LavaderoMotion.slow,
      curve: LavaderoMotion.standard,
    );
  }

  @override
  Widget build(BuildContext context) {
    final t = ref.watch(terminosProvider);
    final contenido = ContenidoInicio.de(ref.watch(verticalActualProvider));
    final catalog = ref.watch(catalogControllerProvider);
    final reservas = ref.watch(myReservationsControllerProvider);
    final authState = ref.watch(authControllerProvider);
    final tenantName = ref.watch(selectedTenantNameProvider);
    final profesionales =
        ref.watch(profesionalesDelInicioProvider).value ?? const [];
    final nombre = authState is AuthAuthenticated
        ? authState.user.nombreCorto
        : null;
    final ahora = DateTime.now();
    final proxima = reservas.proxima(ahora);
    final altoHeroe =
        (MediaQuery.sizeOf(context).height *
                LavaderoSizes.heroeInmersivoFraccion)
            .clamp(
              LavaderoSizes.heroeInmersivoMin,
              LavaderoSizes.heroeInmersivoMax,
            );

    return Scaffold(
      body: RefreshIndicator(
        onRefresh: _refrescar,
        child: CustomScrollView(
          physics: const AlwaysScrollableScrollPhysics(),
          slivers: [
            SliverToBoxAdapter(
              child: HeroeFoto(
                imagen: contenido.heroe,
                alto: altoHeroe,
                child: _HeroeContenido(
                  alto: altoHeroe,
                  negocio: tenantName ?? t.nombreApp,
                  saludo: nombre == null ? 'Hola' : 'Hola, $nombre',
                  titular: contenido.titular,
                  invitacion: t.invitacionCatalogo,
                  onReservar: () => _reservar(null),
                  onVerServicios: _verServicios,
                ),
              ),
            ),
            _SliverContenido(
              sliver: SliverList.list(
                children: [
                  if (reservas.isLoading && reservas.reservas.isEmpty) ...[
                    const _HeroSkeleton(),
                    const SizedBox(height: LavaderoSpacing.xl),
                  ] else if (proxima != null) ...[
                    ProximaReservaHero(
                      key: ValueKey(proxima.id),
                      reserva: proxima,
                      servicio: reservas.servicios[proxima.servicioId],
                      ahora: ahora,
                      onTap: () => ref
                          .read(clienteTabProvider.notifier)
                          .ir(ClienteTab.reservas),
                    ),
                    const SizedBox(height: LavaderoSpacing.xl),
                  ],
                  SectionHeader(
                    key: _servicios,
                    title: 'Servicios',
                    subtitle: catalog.items.isEmpty
                        ? null
                        : 'Toca uno para reservarlo',
                  ),
                  if (catalog.errorMessage != null) ...[
                    ErrorBanner(
                      message: catalog.errorMessage!,
                      onRetry: ref
                          .read(catalogControllerProvider.notifier)
                          .cargar,
                    ),
                    const SizedBox(height: LavaderoSpacing.md),
                  ],
                  if (catalog.isLoading && catalog.items.isEmpty)
                    const _GridSkeleton(columnas: 2)
                  else if (catalog.items.isEmpty &&
                      catalog.errorMessage == null)
                    EmptyState(
                      icon: t.iconoServicio,
                      title: 'Aún no hay servicios',
                      message:
                          '${Terminos.capitalizar(t.esteNegocio)} todavía no publicó servicios.',
                    ),
                ],
              ),
            ),
            if (catalog.items.isNotEmpty)
              _SliverContenido(
                sliver: _ServiciosGrid(
                  servicios: catalog.items,
                  contenido: contenido,
                  onTap: _reservar,
                ),
              ),
            if (profesionales.isNotEmpty) ...[
              const SliverToBoxAdapter(
                child: SizedBox(height: LavaderoSpacing.xxl),
              ),
              _SliverContenido(
                sliver: SliverToBoxAdapter(
                  child: SectionHeader(
                    title: 'Nuestros ${t.empleados}',
                    subtitle: 'Toca uno para reservar con él',
                  ),
                ),
              ),
              _SliverContenido(
                sliver: SliverToBoxAdapter(
                  child: _FilaProfesionales(
                    profesionales: profesionales,
                    onTap: _reservarCon,
                  ),
                ),
              ),
            ],
            const SliverToBoxAdapter(
              child: SizedBox(height: LavaderoSpacing.xxxl),
            ),
            _SliverContenido(
              sliver: SliverToBoxAdapter(
                child: SectionHeader(title: contenido.tituloEscena),
              ),
            ),
            SliverEscenaScroll(cuadros: contenido.cuadros),
            const SliverToBoxAdapter(
              child: SizedBox(height: LavaderoSpacing.xxl),
            ),
            _SliverContenido(
              sliver: SliverToBoxAdapter(
                child: SectionHeader(
                  title: contenido.tituloGaleria,
                  subtitle: 'Desliza para ver más',
                ),
              ),
            ),
            SliverToBoxAdapter(
              child: CarruselIman(
                itemCount: contenido.galeria.length,
                itemBuilder: (context, i) => _FotoGaleria(
                  imagen: contenido.imagen(contenido.galeria[i]),
                ),
              ),
            ),
            SliverToBoxAdapter(
              child: Padding(
                padding: const EdgeInsets.fromLTRB(
                  LavaderoSpacing.lg,
                  LavaderoSpacing.xxl,
                  LavaderoSpacing.lg,
                  LavaderoSpacing.xxxl,
                ),
                child: Center(
                  child: FilledButton.icon(
                    onPressed: () => _reservar(null),
                    icon: Icon(t.iconoServicio),
                    label: const Text('Reservar ahora'),
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// Centra el contenido en [LavaderoSizes.contentMaxWidth] en pantallas anchas
/// (el héroe, la escena y el carrusel van a sangre).
/// Fila horizontal de profesionales (spec 023, punto 5): avatar con iniciales
/// y nombre. Tocar uno abre "Reservar" con esa persona ya elegida.
class _FilaProfesionales extends StatelessWidget {
  const _FilaProfesionales({required this.profesionales, required this.onTap});

  final List<Profesional> profesionales;
  final ValueChanged<String> onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Wrap(
      spacing: LavaderoSpacing.md,
      runSpacing: LavaderoSpacing.md,
      children: [
        for (final p in profesionales)
          Pressable(
            onTap: () => onTap(p.id),
            borderRadius: BorderRadius.circular(LavaderoRadii.lg),
            semanticLabel: 'Reservar con ${p.nombre}',
            child: Container(
              padding: const EdgeInsets.symmetric(
                horizontal: LavaderoSpacing.md,
                vertical: LavaderoSpacing.smd,
              ),
              decoration: BoxDecoration(
                color: theme.colorScheme.surfaceContainerHigh,
                borderRadius: BorderRadius.circular(LavaderoRadii.lg),
                border: Border.all(color: theme.colorScheme.outlineVariant),
              ),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  AvatarInitials(name: p.nombre),
                  const SizedBox(width: LavaderoSpacing.smd),
                  Text(p.nombre, style: theme.textTheme.titleSmall),
                ],
              ),
            ),
          ),
      ],
    );
  }
}

class _SliverContenido extends StatelessWidget {
  const _SliverContenido({required this.sliver});

  final Widget sliver;

  @override
  Widget build(BuildContext context) {
    return SliverLayoutBuilder(
      builder: (context, c) {
        final lado = ((c.crossAxisExtent - LavaderoSizes.contentMaxWidth) / 2)
            .clamp(LavaderoSpacing.lg, double.infinity);
        return SliverPadding(
          padding: EdgeInsets.symmetric(horizontal: lado),
          sliver: sliver,
        );
      },
    );
  }
}

/// Texto y acciones sobre la foto del héroe: barra con el negocio y el perfil
/// arriba, saludo, titular grande y los dos botones dentro de la zona oscura.
class _HeroeContenido extends StatelessWidget {
  const _HeroeContenido({
    required this.alto,
    required this.negocio,
    required this.saludo,
    required this.titular,
    required this.invitacion,
    required this.onReservar,
    required this.onVerServicios,
  });

  final double alto;
  final String negocio;
  final String saludo;
  final String titular;
  final String invitacion;
  final VoidCallback onReservar;
  final VoidCallback onVerServicios;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final blanco = IdentidadVisual.of(context).sobreProfundo;
    return SafeArea(
      bottom: false,
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(
            maxWidth: LavaderoSizes.contentMaxWidth,
          ),
          child: Padding(
            padding: EdgeInsets.fromLTRB(
              LavaderoSpacing.lg,
              LavaderoSpacing.md,
              LavaderoSpacing.lg,
              alto * (1 - HeroeFoto.zonaTexto),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Align(
                        alignment: Alignment.centerLeft,
                        child: LavaderoLogo(
                          size: LavaderoSizes.iconXl,
                          showWordmark: true,
                          onDark: true,
                          label: negocio,
                        ),
                      ),
                    ),
                    const SizedBox(width: LavaderoSpacing.md),
                    const ProfileMenuButton(),
                  ],
                ),
                const Spacer(),
                FadeSlideIn(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        saludo.toUpperCase(),
                        style: theme.textTheme.labelLarge?.copyWith(
                          color: IdentidadVisual.of(context).acento,
                          letterSpacing: LavaderoTypography.trackingEtiqueta,
                        ),
                      ),
                      const SizedBox(height: LavaderoSpacing.sm),
                      Text(
                        titular,
                        // En el celular, un punto menos: el titular cabe en
                        // dos líneas aun con el texto agrandado.
                        style:
                            (MediaQuery.sizeOf(context).width <
                                        LavaderoBreakpoints.compact
                                    ? theme.textTheme.displayMedium
                                    : theme.textTheme.displayLarge)
                                ?.copyWith(color: blanco),
                      ),
                      const SizedBox(height: LavaderoSpacing.sm),
                      Text(
                        invitacion,
                        style: theme.textTheme.titleMedium?.copyWith(
                          color: blanco.withValues(alpha: 0.85),
                        ),
                      ),
                      const SizedBox(height: LavaderoSpacing.lg),
                      Wrap(
                        spacing: LavaderoSpacing.smd,
                        runSpacing: LavaderoSpacing.smd,
                        children: [
                          FilledButton(
                            onPressed: onReservar,
                            child: const Text('Reservar'),
                          ),
                          OutlinedButton(
                            onPressed: onVerServicios,
                            style: OutlinedButton.styleFrom(
                              foregroundColor: blanco,
                              side: BorderSide(
                                color: blanco.withValues(alpha: 0.6),
                              ),
                            ),
                            child: const Text('Ver servicios'),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// Grilla de tarjetas con foto: 2 columnas en el celular, 3 en tableta y 4 en
/// escritorio. Cada fila entra al aparecer.
class _ServiciosGrid extends StatelessWidget {
  const _ServiciosGrid({
    required this.servicios,
    required this.contenido,
    required this.onTap,
  });

  final List<ServiceItem> servicios;
  final ContenidoInicio contenido;
  final ValueChanged<ServiceItem> onTap;

  @override
  Widget build(BuildContext context) {
    return SliverLayoutBuilder(
      builder: (context, c) {
        final ancho = c.crossAxisExtent;
        final columnas = ancho >= LavaderoBreakpoints.kpis4
            ? 4
            : ancho >= LavaderoBreakpoints.kpis2
            ? 3
            : 2;
        final filas = <List<int>>[
          for (var i = 0; i < servicios.length; i += columnas)
            [
              for (
                var j = i;
                j < (i + columnas).clamp(0, servicios.length);
                j++
              )
                j,
            ],
        ];
        return SliverList.separated(
          itemCount: filas.length,
          separatorBuilder: (_, _) =>
              const SizedBox(height: LavaderoSpacing.smd),
          itemBuilder: (context, f) => ScrollReveal(
            key: ValueKey(servicios[filas[f].first].id),
            index: f,
            child: Row(
              children: [
                for (var c = 0; c < columnas; c++) ...[
                  if (c > 0) const SizedBox(width: LavaderoSpacing.smd),
                  Expanded(
                    child: c < filas[f].length
                        ? ServicioCard(
                            servicio: servicios[filas[f][c]],
                            imagen: contenido.fotoServicio(filas[f][c]),
                            onTap: () => onTap(servicios[filas[f][c]]),
                          )
                        : const SizedBox.shrink(),
                  ),
                ],
              ],
            ),
          ),
        );
      },
    );
  }
}

/// Una foto del carrusel de trabajos, con la misma inclinación que las
/// tarjetas de servicio.
class _FotoGaleria extends StatelessWidget {
  const _FotoGaleria({required this.imagen});

  final ImageProvider imagen;

  static const _radio = BorderRadius.all(Radius.circular(LavaderoRadii.xl));

  @override
  Widget build(BuildContext context) {
    return InclinacionPuntero(
      borderRadius: _radio,
      child: ClipRRect(
        borderRadius: _radio,
        child: Image(
          image: imagen,
          fit: BoxFit.cover,
          width: double.infinity,
          height: double.infinity,
          excludeFromSemantics: true,
        ),
      ),
    );
  }
}

class _HeroSkeleton extends StatelessWidget {
  const _HeroSkeleton();

  @override
  Widget build(BuildContext context) {
    return const Skeleton(
      height: LavaderoSizes.avatarLg * 2 + LavaderoSpacing.xl,
      radius: LavaderoRadii.lg,
    );
  }
}

class _GridSkeleton extends StatelessWidget {
  const _GridSkeleton({required this.columnas});

  final int columnas;

  @override
  Widget build(BuildContext context) {
    return SkeletonScope(
      child: Column(
        children: [
          for (var f = 0; f < 2; f++) ...[
            if (f > 0) const SizedBox(height: LavaderoSpacing.smd),
            Row(
              children: [
                for (var c = 0; c < columnas; c++) ...[
                  if (c > 0) const SizedBox(width: LavaderoSpacing.smd),
                  const Expanded(
                    child: Skeleton(
                      height: LavaderoSizes.avatarLg * 2 + LavaderoSpacing.lg,
                      radius: LavaderoRadii.lg,
                    ),
                  ),
                ],
              ],
            ),
          ],
        ],
      ),
    );
  }
}
