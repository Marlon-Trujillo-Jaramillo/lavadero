import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lavadero_core/lavadero_core.dart';
import 'package:mobile_app/app/di/providers.dart';
import 'package:mobile_app/features/auth/application/auth_controller.dart';
import 'package:mobile_app/features/client/profile/contacto_whatsapp_sheet.dart';
import 'package:mobile_app/features/shared/widgets/profile_menu_button.dart';
import 'package:mocktail/mocktail.dart';

class MockContactoClienteRepository extends Mock
    implements ContactoClienteRepository {}

class MockAuthRepository extends Mock implements AuthRepository {}

class _AuthFalso extends AuthController {
  _AuthFalso(this._user);

  final UserProfile _user;

  @override
  AuthState build() => AuthAuthenticated(_user);
}

const _textoConsentimiento = 'Acepto recibir avisos de mi reserva por WhatsApp';

final _aceptado = ContactoCliente(
  telefono: '3001234567',
  aceptaWhatsapp: true,
  aceptaWhatsappEn: DateTime.utc(2026, 11, 29, 15),
);

void main() {
  late MockContactoClienteRepository repo;
  late MockAuthRepository auth;

  setUp(() {
    repo = MockContactoClienteRepository();
    auth = MockAuthRepository();
    when(() => auth.restoreSession()).thenAnswer((_) async => null);
  });

  Future<void> abrirHoja(WidgetTester tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          contactoClienteRepositoryProvider.overrideWithValue(repo),
          authRepositoryProvider.overrideWithValue(auth),
        ],
        child: MaterialApp(
          theme: LavaderoTheme.light(),
          home: Scaffold(
            body: Builder(
              builder: (context) => TextButton(
                onPressed: () => abrirContactoWhatsapp(context),
                child: const Text('Abrir'),
              ),
            ),
          ),
        ),
      ),
    );
    await tester.tap(find.text('Abrir'));
    await tester.pumpAndSettle();
  }

  Switch interruptor(WidgetTester tester) =>
      tester.widget<Switch>(find.byType(Switch));

  testWidgets(
    'muestra el texto claro del consentimiento y los datos guardados',
    (tester) async {
      when(() => repo.obtener()).thenAnswer((_) async => _aceptado);
      await abrirHoja(tester);

      expect(find.text('Avisos por WhatsApp'), findsOneWidget);
      expect(find.text(_textoConsentimiento), findsOneWidget);
      expect(find.textContaining('No enviamos publicidad'), findsOneWidget);
      expect(find.text('3001234567'), findsOneWidget);
      expect(interruptor(tester).value, isTrue);
    },
  );

  testWidgets('un cliente nuevo ve el campo vacío y el interruptor apagado', (
    tester,
  ) async {
    when(() => repo.obtener()).thenAnswer((_) async => const ContactoCliente());
    await abrirHoja(tester);

    expect(interruptor(tester).value, isFalse);
    expect(
      tester.widget<TextFormField>(find.byType(TextFormField)).controller!.text,
      isEmpty,
    );
  });

  testWidgets('aceptar sin celular no llama al backend y pide el celular', (
    tester,
  ) async {
    when(() => repo.obtener()).thenAnswer((_) async => const ContactoCliente());
    await abrirHoja(tester);

    await tester.tap(find.byType(Switch));
    await tester.pump();
    await tester.tap(find.text('Guardar'));
    await tester.pumpAndSettle();

    expect(find.text('Ingresa tu celular para recibir avisos'), findsOneWidget);
    verifyNever(
      () => repo.guardar(
        telefono: any(named: 'telefono'),
        aceptaWhatsapp: any(named: 'aceptaWhatsapp'),
      ),
    );
  });

  testWidgets('un celular con formato inválido muestra el error del campo', (
    tester,
  ) async {
    when(() => repo.obtener()).thenAnswer((_) async => const ContactoCliente());
    await abrirHoja(tester);

    await tester.enterText(find.byType(TextFormField), '12345');
    await tester.tap(find.text('Guardar'));
    await tester.pumpAndSettle();

    expect(find.textContaining('10 dígitos que empiece por 3'), findsOneWidget);
    verifyNever(
      () => repo.guardar(
        telefono: any(named: 'telefono'),
        aceptaWhatsapp: any(named: 'aceptaWhatsapp'),
      ),
    );
  });

  testWidgets('guardar con celular y consentimiento llama al backend y avisa', (
    tester,
  ) async {
    when(() => repo.obtener()).thenAnswer((_) async => const ContactoCliente());
    when(
      () => repo.guardar(
        telefono: any(named: 'telefono'),
        aceptaWhatsapp: any(named: 'aceptaWhatsapp'),
      ),
    ).thenAnswer((_) async => _aceptado);
    await abrirHoja(tester);

    await tester.enterText(find.byType(TextFormField), '300 123 4567');
    await tester.tap(find.byType(Switch));
    await tester.pump();
    await tester.tap(find.text('Guardar'));
    await tester.pumpAndSettle();

    verify(
      () => repo.guardar(telefono: '300 123 4567', aceptaWhatsapp: true),
    ).called(1);
    expect(find.text('Guardar'), findsNothing);
    expect(
      find.text('Te avisaremos por WhatsApp sobre tus reservas'),
      findsOneWidget,
    );
  });

  testWidgets('retirar el consentimiento guarda aceptaWhatsapp en false', (
    tester,
  ) async {
    when(() => repo.obtener()).thenAnswer((_) async => _aceptado);
    when(
      () => repo.guardar(
        telefono: any(named: 'telefono'),
        aceptaWhatsapp: any(named: 'aceptaWhatsapp'),
      ),
    ).thenAnswer((_) async => const ContactoCliente(telefono: '3001234567'));
    await abrirHoja(tester);

    await tester.tap(find.byType(Switch));
    await tester.pump();
    await tester.tap(find.text('Guardar'));
    await tester.pumpAndSettle();

    verify(
      () => repo.guardar(telefono: '3001234567', aceptaWhatsapp: false),
    ).called(1);
    expect(find.text('Ya no recibirás avisos por WhatsApp'), findsOneWidget);
  });

  testWidgets('un error del backend se muestra sin cerrar la hoja', (
    tester,
  ) async {
    when(() => repo.obtener()).thenAnswer((_) async => const ContactoCliente());
    when(
      () => repo.guardar(
        telefono: any(named: 'telefono'),
        aceptaWhatsapp: any(named: 'aceptaWhatsapp'),
      ),
    ).thenThrow(
      const ApiException(message: 'Celular no válido', statusCode: 400),
    );
    await abrirHoja(tester);

    await tester.enterText(find.byType(TextFormField), '3001234567');
    await tester.tap(find.text('Guardar'));
    await tester.pumpAndSettle();

    expect(find.text('Celular no válido'), findsOneWidget);
    expect(find.text('Guardar'), findsOneWidget);
  });

  testWidgets('si no carga, ofrece reintentar', (tester) async {
    when(
      () => repo.obtener(),
    ).thenThrow(const ApiException(message: 'Sin conexión'));
    await abrirHoja(tester);

    expect(find.text('Sin conexión'), findsOneWidget);
    expect(find.byType(Switch), findsNothing);
  });

  group('entrada desde el menú de la cuenta', () {
    Future<void> abrirMenu(WidgetTester tester, UserProfile user) async {
      await tester.pumpWidget(
        ProviderScope(
          overrides: [
            contactoClienteRepositoryProvider.overrideWithValue(repo),
            authRepositoryProvider.overrideWithValue(auth),
            authControllerProvider.overrideWith(() => _AuthFalso(user)),
          ],
          child: MaterialApp(
            theme: LavaderoTheme.light(),
            home: const Scaffold(body: Center(child: ProfileMenuButton())),
          ),
        ),
      );
      await tester.tap(find.byType(ProfileMenuButton));
      await tester.pumpAndSettle();
    }

    testWidgets('el cliente ve "Avisos por WhatsApp" y abre la hoja', (
      tester,
    ) async {
      when(() => repo.obtener()).thenAnswer((_) async => _aceptado);
      await abrirMenu(
        tester,
        const UserProfile(
          id: 'u-1',
          email: 'ana@correo.com',
          roles: [UserRole.cliente],
        ),
      );

      await tester.tap(find.text('Avisos por WhatsApp'));
      await tester.pumpAndSettle();

      expect(find.text(_textoConsentimiento), findsOneWidget);
    });

    testWidgets('el empleado no ve la opción de avisos', (tester) async {
      await abrirMenu(
        tester,
        const UserProfile(
          id: 'u-2',
          email: 'luis@lavadero.com',
          roles: [UserRole.empleado],
        ),
      );

      expect(find.text('Cerrar sesión'), findsOneWidget);
      expect(find.text('Avisos por WhatsApp'), findsNothing);
    });
  });
}
