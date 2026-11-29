import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:provider/provider.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:attend_pulse/providers/catalog_provider.dart';
import 'package:attend_pulse/providers/settings_provider.dart';
import 'package:attend_pulse/screens/settings/submenus/subjects_teachers_screen.dart';
import 'package:attend_pulse/screens/timetable/add_edit_class_dialog.dart';
import 'package:attend_pulse/services/storage_service.dart';

void main() {
  late CatalogProvider catalogProvider;
  late SettingsProvider settingsProvider;

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    final prefs = await SharedPreferences.getInstance();
    final storage = StorageService(prefs);
    catalogProvider = CatalogProvider(storage);
    settingsProvider = SettingsProvider(storage);
  });

  Widget wrapWithApp(Widget child) {
    return MultiProvider(
      providers: [
        ChangeNotifierProvider<CatalogProvider>.value(value: catalogProvider),
        ChangeNotifierProvider<SettingsProvider>.value(value: settingsProvider),
      ],
      child: MaterialApp(home: child),
    );
  }

  testWidgets('SubjectsTeachersScreen Add Subject dialog saves cleanly without assertions', (tester) async {
    await tester.pumpWidget(wrapWithApp(const SubjectsTeachersScreen()));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Add Subject'));
    await tester.pumpAndSettle();

    await tester.enterText(find.byType(TextField), 'Operating Systems');
    await tester.tap(find.widgetWithText(ElevatedButton, 'Add'));
    await tester.pumpAndSettle();

    expect(find.text('Operating Systems'), findsOneWidget);
  });

  testWidgets('SubjectsTeachersScreen Add Teacher dialog saves cleanly without assertions', (tester) async {
    await tester.pumpWidget(wrapWithApp(const SubjectsTeachersScreen()));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Teachers'));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Add Teacher'));
    await tester.pumpAndSettle();

    await tester.enterText(find.byType(TextField), 'Dr. Anita Sharma');
    await tester.tap(find.widgetWithText(ElevatedButton, 'Add'));
    await tester.pumpAndSettle();

    expect(find.text('Dr. Anita Sharma'), findsOneWidget);
  });

  testWidgets('AddEditClassDialog Quick Add Subject and Quick Add Teacher save cleanly', (tester) async {
    await tester.pumpWidget(
      wrapWithApp(
        Scaffold(
          body: Builder(
            builder: (context) => ElevatedButton(
              onPressed: () {
                showDialog<void>(
                  context: context,
                  builder: (_) => AddEditClassDialog(onSave: (_) {}),
                );
              },
              child: const Text('Open Routine Dialog'),
            ),
          ),
        ),
      ),
    );

    await tester.tap(find.text('Open Routine Dialog'));
    await tester.pumpAndSettle();

    // Quick Add Subject
    await tester.tap(find.text('Add Subject'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField).last, 'Compilers');
    await tester.tap(find.widgetWithText(ElevatedButton, 'Add Subject'));
    await tester.pumpAndSettle();

    expect(catalogProvider.subjects.any((s) => s.name == 'Compilers'), isTrue);

    // Quick Add Teacher
    await tester.tap(find.text('Add Teacher'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField).last, 'Prof. Verma');
    await tester.tap(find.widgetWithText(ElevatedButton, 'Add Teacher'));
    await tester.pumpAndSettle();

    expect(catalogProvider.teachers.any((t) => t.name == 'Prof. Verma'), isTrue);
  });
}
