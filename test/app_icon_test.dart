import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:attend_pulse/models/app_settings.dart';
import 'package:attend_pulse/providers/settings_provider.dart';
import 'package:attend_pulse/services/storage_service.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  test('AppSettings serializes and defaults appIconColor backward-compatibly', () {
    final legacy = AppSettings.fromJson({'themeMode': 'light'});
    expect(legacy.appIconColor, AppColorOption.irisPastel);

    const updated = AppSettings(appIconColor: AppColorOption.emerald);
    final roundTrip = AppSettings.fromJson(updated.toJson());
    expect(roundTrip.appIconColor, AppColorOption.emerald);
  });

  test('SettingsProvider.setAppIconColor persists safely when native channel is absent', () async {
    SharedPreferences.setMockInitialValues({});
    final prefs = await SharedPreferences.getInstance();
    final storage = StorageService(prefs);
    final provider = SettingsProvider(storage);

    expect(provider.appIconColor, AppColorOption.irisPastel);

    await provider.setAppIconColor(AppColorOption.blue);
    expect(provider.appIconColor, AppColorOption.blue);

    final reloaded = SettingsProvider(storage);
    expect(reloaded.appIconColor, AppColorOption.blue);
  });
}
