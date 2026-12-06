import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:lavadero_core/lavadero_core.dart';

import '../../app/di/terminos_provider.dart';
import 'booking/application/booking_controller.dart';
import 'booking/booking_screen.dart';
import 'catalog/application/catalog_controller.dart';
import 'catalog/catalog_screen.dart';
import 'client_navigation.dart';
import 'reservations/application/my_reservations_controller.dart';
import 'reservations/presentation/my_reservations_screen.dart';
import 'vehicles/vehicles_screen.dart';

/// Shell de navegación para usuarios con rol CLIENTE. "Cerrar sesión" vive
/// en el avatar de cada pantalla (`ProfileMenuButton`), no en la barra.
class ClienteShell extends ConsumerStatefulWidget {
  const ClienteShell({super.key});

  @override
  ConsumerState<ClienteShell> createState() => _ClienteShellState();
}

class _ClienteShellState extends ConsumerState<ClienteShell> {
  static const _screens = {
    ClienteTab.inicio: CatalogScreen(),
    ClienteTab.reservar: BookingScreen(),
    ClienteTab.reservas: MyReservationsScreen(),
    ClienteTab.vehiculos: VehiclesScreen(),
  };

  @override
  void initState() {
    super.initState();
    // Los controllers no son autoDispose: sin esto, tras cerrar sesión y
    // entrar con otra cuenta en el mismo dispositivo se veían las reservas
    // (y la pestaña) de la cuenta anterior hasta refrescar a mano.
    // (`ref` no puede usarse aún en initState: se va directo al container.)
    ProviderScope.containerOf(context, listen: false)
      ..invalidate(clienteTabProvider)
      ..invalidate(catalogControllerProvider)
      ..invalidate(bookingControllerProvider)
      ..invalidate(servicioElegidoProvider)
      ..invalidate(profesionalElegidoProvider)
      ..invalidate(profesionalesDelInicioProvider)
      ..invalidate(myReservationsControllerProvider);
  }

  @override
  Widget build(BuildContext context) {
    final tab = ref.watch(clienteTabProvider);
    final t = ref.watch(terminosProvider);
    final tabs = [
      ClienteTab.inicio,
      ClienteTab.reservar,
      ClienteTab.reservas,
      if (t.usaVehiculos) ClienteTab.vehiculos,
    ];
    final tabVisible = tabs.contains(tab) ? tab : ClienteTab.inicio;

    return Scaffold(
      body: AnimatedSwitcher(
        duration: LavaderoMotion.normal,
        child: KeyedSubtree(
          key: ValueKey(tabVisible),
          child: _screens[tabVisible]!,
        ),
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: tabs.indexOf(tabVisible),
        onDestinationSelected: (i) =>
            ref.read(clienteTabProvider.notifier).ir(tabs[i]),
        destinations: [
          const NavigationDestination(
            icon: Icon(Icons.home_outlined),
            selectedIcon: Icon(Icons.home_rounded),
            label: 'Inicio',
          ),
          const NavigationDestination(
            icon: Icon(Icons.add_circle_outline_rounded),
            selectedIcon: Icon(Icons.add_circle_rounded),
            label: 'Reservar',
          ),
          const NavigationDestination(
            icon: Icon(Icons.event_note_outlined),
            selectedIcon: Icon(Icons.event_note_rounded),
            label: 'Mis reservas',
          ),
          if (t.usaVehiculos)
            const NavigationDestination(
              icon: Icon(Icons.directions_car_outlined),
              selectedIcon: Icon(Icons.directions_car_rounded),
              label: 'Vehículos',
            ),
        ],
      ),
    );
  }
}
