import 'dart:io';
import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';
import 'package:path_provider/path_provider.dart';
import '../models/subject.dart';
import '../models/teacher.dart';
import '../services/storage_service.dart';

class CatalogProvider extends ChangeNotifier {
  final StorageService _storageService;
  List<SubjectModel> _subjects = [];
  List<TeacherModel> _teachers = [];

  CatalogProvider(this._storageService) {
    _subjects = _storageService.loadSubjects();
    _teachers = _storageService.loadTeachers();
    _seedSubjectsFromTimetablesIfNeeded();
  }

  List<SubjectModel> get subjects => List.unmodifiable(_subjects);
  List<TeacherModel> get teachers => List.unmodifiable(_teachers);

  void _seedSubjectsFromTimetablesIfNeeded() {
    if (_storageService.hasSavedSubjectsKey() || _subjects.isNotEmpty) {
      return;
    }

    final timetables = _storageService.loadTimetables();
    final seenNames = <String>{};
    final seeded = <SubjectModel>[];
    var counter = 0;

    for (final tt in timetables) {
      for (final session in tt.sessions) {
        final trimmed = session.subject.trim();
        if (trimmed.isEmpty) continue;
        final lower = trimmed.toLowerCase();
        if (seenNames.add(lower)) {
          seeded.add(
            SubjectModel(
              id: 'sub_seed_${DateTime.now().millisecondsSinceEpoch}_${counter++}',
              name: trimmed,
              iconKey: _guessIconKey(trimmed),
              colorValue: session.colorValue,
            ),
          );
        }
      }
    }

    if (seeded.isNotEmpty) {
      _subjects = seeded;
      _storageService.saveSubjects(_subjects);
    }
  }

  static String _guessIconKey(String subjectName) {
    final lower = subjectName.toLowerCase();
    if (lower.contains('math') || lower.contains('calc') || lower.contains('algebra') || lower.contains('stat')) {
      return 'math';
    }
    if (lower.contains('code') || lower.contains('comp') || lower.contains('algo') || lower.contains('data') || lower.contains('soft') || lower.contains('cs')) {
      return 'coding';
    }
    if (lower.contains('phys') || lower.contains('chem') || lower.contains('lab')) {
      return 'science';
    }
    if (lower.contains('bio') || lower.contains('genet') || lower.contains('botany') || lower.contains('zoology')) {
      return 'biology';
    }
    if (lower.contains('eng') || lower.contains('lang') || lower.contains('lit') || lower.contains('hindi') || lower.contains('french')) {
      return 'language';
    }
    if (lower.contains('hist') || lower.contains('civics') || lower.contains('law')) {
      return 'history';
    }
    if (lower.contains('econ') || lower.contains('fin') || lower.contains('acc') || lower.contains('comm')) {
      return 'economics';
    }
    if (lower.contains('art') || lower.contains('design') || lower.contains('draw') || lower.contains('music')) {
      return 'arts';
    }
    if (lower.contains('sport') || lower.contains('pe') || lower.contains('gym')) {
      return 'sports';
    }
    return 'general';
  }

  /// Copies a picked image into the persistent app documents directory so it survives cache clears.
  Future<String> persistPickedImage(XFile pickedFile, {required String prefix}) async {
    final docsDir = await getApplicationDocumentsDirectory();
    final imagesDir = Directory('${docsDir.path}${Platform.pathSeparator}catalog_images');
    if (!await imagesDir.exists()) {
      await imagesDir.create(recursive: true);
    }

    final sourcePath = pickedFile.path;
    final lastDot = sourcePath.lastIndexOf('.');
    final lastSep = sourcePath.lastIndexOf(Platform.pathSeparator);
    final ext = (lastDot > lastSep && lastDot != -1) ? sourcePath.substring(lastDot) : '.jpg';
    final fileName = '${prefix}_${DateTime.now().microsecondsSinceEpoch}$ext';
    final destPath = '${imagesDir.path}${Platform.pathSeparator}$fileName';

    final copied = await File(sourcePath).copy(destPath);
    return copied.path;
  }

  Future<void> deleteManagedImage(String? imagePath) async {
    if (imagePath == null || imagePath.isEmpty) return;
    try {
      final docsDir = await getApplicationDocumentsDirectory();
      final managedPrefix = '${docsDir.path}${Platform.pathSeparator}catalog_images${Platform.pathSeparator}';
      if (!imagePath.startsWith(managedPrefix)) return;
      final file = File(imagePath);
      if (await file.exists()) {
        await file.delete();
      }
    } catch (_) {
      // Ignore file deletion errors so state updates remain resilient.
    }
  }

  SubjectModel? subjectById(String id) {
    for (final s in _subjects) {
      if (s.id == id) return s;
    }
    return null;
  }

  SubjectModel? findSubject({String? subjectId, String? subjectName}) {
    if (subjectId != null && subjectId.isNotEmpty) {
      final byId = subjectById(subjectId);
      if (byId != null) return byId;
    }
    if (subjectName != null && subjectName.trim().isNotEmpty) {
      final target = subjectName.trim().toLowerCase();
      for (final s in _subjects) {
        if (s.name.trim().toLowerCase() == target) {
          return s;
        }
      }
    }
    return null;
  }

  TeacherModel? teacherById(String id) {
    for (final t in _teachers) {
      if (t.id == id) return t;
    }
    return null;
  }

  Future<void> linkSubjectToTeacher({
    required String teacherId,
    required String subjectId,
  }) async {
    final idx = _teachers.indexWhere((t) => t.id == teacherId);
    if (idx == -1) return;
    final teacher = _teachers[idx];
    if (teacher.subjectIds.contains(subjectId)) return;

    _teachers[idx] = teacher.copyWith(
      subjectIds: [...teacher.subjectIds, subjectId],
    );
    notifyListeners();
    await _storageService.saveTeachers(_teachers);
  }

  List<TeacherModel> teachersForSubject(String subjectId) {
    return _teachers.where((t) => t.subjectIds.contains(subjectId)).toList();
  }

  List<SubjectModel> subjectsForTeacher(TeacherModel teacher) {
    final idSet = teacher.subjectIds.toSet();
    return _subjects.where((s) => idSet.contains(s.id)).toList();
  }

  // --- Subject CRUD ---
  Future<SubjectModel> addSubject({
    required String name,
    String iconKey = 'general',
    String? imagePath,
    int? colorValue,
  }) async {
    final subject = SubjectModel(
      id: 'sub_${DateTime.now().microsecondsSinceEpoch}',
      name: name.trim(),
      iconKey: iconKey,
      imagePath: imagePath,
      colorValue: colorValue,
    );
    _subjects.add(subject);
    notifyListeners();
    await _storageService.saveSubjects(_subjects);
    return subject;
  }

  Future<void> updateSubject(SubjectModel updated) async {
    final idx = _subjects.indexWhere((s) => s.id == updated.id);
    if (idx == -1) return;

    final previousImage = _subjects[idx].imagePath;
    _subjects[idx] = updated;
    notifyListeners();
    await _storageService.saveSubjects(_subjects);

    if (previousImage != null && previousImage != updated.imagePath) {
      await deleteManagedImage(previousImage);
    }
  }

  Future<void> deleteSubject(String subjectId) async {
    final idx = _subjects.indexWhere((s) => s.id == subjectId);
    if (idx == -1) return;

    final oldImage = _subjects[idx].imagePath;
    _subjects.removeAt(idx);

    var teachersChanged = false;
    _teachers = _teachers.map((t) {
      if (!t.subjectIds.contains(subjectId)) return t;
      teachersChanged = true;
      return t.copyWith(
        subjectIds: t.subjectIds.where((id) => id != subjectId).toList(),
      );
    }).toList();

    notifyListeners();
    await _storageService.saveSubjects(_subjects);
    if (teachersChanged) {
      await _storageService.saveTeachers(_teachers);
    }
    await deleteManagedImage(oldImage);
  }

  // --- Teacher CRUD ---
  Future<TeacherModel> addTeacher({
    required String name,
    String defaultIcon = 'male',
    String? imagePath,
    List<String> subjectIds = const [],
  }) async {
    final teacher = TeacherModel(
      id: 'tch_${DateTime.now().microsecondsSinceEpoch}',
      name: name.trim(),
      defaultIcon: defaultIcon == 'female' ? 'female' : 'male',
      imagePath: imagePath,
      subjectIds: List<String>.from(subjectIds),
    );
    _teachers.add(teacher);
    notifyListeners();
    await _storageService.saveTeachers(_teachers);
    return teacher;
  }

  Future<void> updateTeacher(TeacherModel updated) async {
    final idx = _teachers.indexWhere((t) => t.id == updated.id);
    if (idx == -1) return;

    final previousImage = _teachers[idx].imagePath;
    _teachers[idx] = updated;
    notifyListeners();
    await _storageService.saveTeachers(_teachers);

    if (previousImage != null && previousImage != updated.imagePath) {
      await deleteManagedImage(previousImage);
    }
  }

  Future<void> deleteTeacher(String teacherId) async {
    final idx = _teachers.indexWhere((t) => t.id == teacherId);
    if (idx == -1) return;

    final oldImage = _teachers[idx].imagePath;
    _teachers.removeAt(idx);
    notifyListeners();
    await _storageService.saveTeachers(_teachers);
    await deleteManagedImage(oldImage);
  }

  // --- Backup Restore ---
  Future<void> replaceAll({
    required List<SubjectModel> subjects,
    required List<TeacherModel> teachers,
  }) async {
    final newPaths = <String>{
      for (final s in subjects)
        if (s.imagePath != null) s.imagePath!,
      for (final t in teachers)
        if (t.imagePath != null) t.imagePath!,
    };
    final oldPaths = <String>{
      for (final s in _subjects)
        if (s.imagePath != null) s.imagePath!,
      for (final t in _teachers)
        if (t.imagePath != null) t.imagePath!,
    };

    final validSubjectIds = subjects.map((s) => s.id).toSet();
    _subjects = List<SubjectModel>.from(subjects);
    _teachers = teachers
        .map(
          (t) => t.copyWith(
            subjectIds: t.subjectIds.where(validSubjectIds.contains).toList(),
          ),
        )
        .toList();

    notifyListeners();
    await _storageService.saveSubjects(_subjects);
    await _storageService.saveTeachers(_teachers);

    for (final removedPath in oldPaths.difference(newPaths)) {
      await deleteManagedImage(removedPath);
    }
  }
}
