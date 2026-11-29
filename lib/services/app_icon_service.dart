import 'package:flutter/services.dart';
import '../models/app_settings.dart';

class AppIconService {
  static const MethodChannel _channel = MethodChannel('com.obhirup.attendease/app_icon');

  /// Switches the Android launcher activity-alias to match [option].
  /// Returns true if the native switch succeeded, or false in headless/test environments.
  static Future<bool> setAppIcon(AppColorOption option) async {
    try {
      final result = await _channel.invokeMethod<bool>(
        'setIcon',
        {'iconName': option.name},
      );
      return result ?? false;
    } on MissingPluginException {
      return false;
    } on PlatformException {
      return false;
    }
  }

  /// Queries the currently active Android launcher icon option, or null if unavailable.
  static Future<AppColorOption?> getCurrentAppIcon() async {
    try {
      final name = await _channel.invokeMethod<String>('getCurrentIcon');
      if (name == null || name.isEmpty) return null;
      return AppColorOption.fromName(name);
    } on MissingPluginException {
      return null;
    } on PlatformException {
      return null;
    }
  }
}
