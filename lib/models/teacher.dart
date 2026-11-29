class TeacherModel {
  final String id;
  final String name;
  final String defaultIcon; // 'male' or 'female'
  final String? imagePath;
  final List<String> subjectIds;

  const TeacherModel({
    required this.id,
    required this.name,
    this.defaultIcon = 'male',
    this.imagePath,
    this.subjectIds = const [],
  });

  Map<String, dynamic> toJson() => {
    'id': id,
    'name': name,
    'defaultIcon': defaultIcon,
    'imagePath': imagePath,
    'subjectIds': subjectIds,
  };

  factory TeacherModel.fromJson(Map<String, dynamic> json) {
    final rawIcon = json['defaultIcon'] as String?;
    final normalizedIcon = rawIcon == 'female' ? 'female' : 'male';
    return TeacherModel(
      id: json['id'] as String? ?? '',
      name: json['name'] as String? ?? 'Unnamed Teacher',
      defaultIcon: normalizedIcon,
      imagePath: json['imagePath'] as String?,
      subjectIds: (json['subjectIds'] as List<dynamic>?)
              ?.map((e) => e.toString())
              .toList() ??
          const [],
    );
  }

  TeacherModel copyWith({
    String? id,
    String? name,
    String? defaultIcon,
    String? imagePath,
    bool clearImagePath = false,
    List<String>? subjectIds,
  }) {
    return TeacherModel(
      id: id ?? this.id,
      name: name ?? this.name,
      defaultIcon: defaultIcon ?? this.defaultIcon,
      imagePath: clearImagePath ? null : (imagePath ?? this.imagePath),
      subjectIds: subjectIds ?? this.subjectIds,
    );
  }
}
