class Holiday {
  final String id;
  final String date; // YYYY-MM-DD
  final String title;
  final bool isPublic;
  final bool isCustom;
  final bool? grantAttendance; // null = follow app-wide setting

  const Holiday({
    required this.id,
    required this.date,
    required this.title,
    this.isPublic = false,
    this.isCustom = true,
    this.grantAttendance,
  });

  Map<String, dynamic> toJson() => {
    'id': id,
    'date': date,
    'title': title,
    'isPublic': isPublic,
    'isCustom': isCustom,
    'grantAttendance': grantAttendance,
  };

  factory Holiday.fromJson(Map<String, dynamic> json) => Holiday(
    id: json['id'] as String,
    date: json['date'] as String,
    title: json['title'] as String? ?? 'Holiday',
    isPublic: json['isPublic'] as bool? ?? false,
    isCustom: json['isCustom'] as bool? ?? true,
    grantAttendance: json['grantAttendance'] as bool?,
  );

  Holiday copyWith({
    String? id,
    String? date,
    String? title,
    bool? isPublic,
    bool? isCustom,
    bool? grantAttendance,
    bool clearGrantAttendance = false,
  }) {
    return Holiday(
      id: id ?? this.id,
      date: date ?? this.date,
      title: title ?? this.title,
      isPublic: isPublic ?? this.isPublic,
      isCustom: isCustom ?? this.isCustom,
      grantAttendance: clearGrantAttendance ? null : (grantAttendance ?? this.grantAttendance),
    );
  }
}
