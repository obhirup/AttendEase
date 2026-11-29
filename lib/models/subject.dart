class SubjectModel {
  final String id;
  final String name;
  final String iconKey;
  final String? imagePath;
  final int? colorValue;

  const SubjectModel({
    required this.id,
    required this.name,
    this.iconKey = 'general',
    this.imagePath,
    this.colorValue,
  });

  Map<String, dynamic> toJson() => {
    'id': id,
    'name': name,
    'iconKey': iconKey,
    'imagePath': imagePath,
    'colorValue': colorValue,
  };

  factory SubjectModel.fromJson(Map<String, dynamic> json) => SubjectModel(
    id: json['id'] as String? ?? '',
    name: json['name'] as String? ?? 'Untitled Subject',
    iconKey: json['iconKey'] as String? ?? 'general',
    imagePath: json['imagePath'] as String?,
    colorValue: (json['colorValue'] as num?)?.toInt(),
  );

  SubjectModel copyWith({
    String? id,
    String? name,
    String? iconKey,
    String? imagePath,
    bool clearImagePath = false,
    int? colorValue,
    bool clearColorValue = false,
  }) {
    return SubjectModel(
      id: id ?? this.id,
      name: name ?? this.name,
      iconKey: iconKey ?? this.iconKey,
      imagePath: clearImagePath ? null : (imagePath ?? this.imagePath),
      colorValue: clearColorValue ? null : (colorValue ?? this.colorValue),
    );
  }
}
