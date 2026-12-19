import 'package:glucomate/features/medication/medication_api.dart';
import 'package:mocktail/mocktail.dart';

class MockMedicationApi extends Mock implements MedicationApi {}

Map<String, dynamic> scheduleJson({
  int id = 1,
  String slot = 'AFTER_BREAKFAST',
  String slotLabel = '아침 식후',
  String? customTime,
  List<String> labels = const ['아침 약'],
  String repeat = 'DAILY',
  List<int> daysOfWeek = const [],
}) => {
  'id': id,
  'slot': slot,
  'slotLabel': slotLabel,
  'customTime': customTime,
  'labels': labels,
  'repeat': repeat,
  'daysOfWeek': daysOfWeek,
};

Map<String, dynamic> logJson({
  int scheduleId = 1,
  String slot = 'AFTER_BREAKFAST',
  String slotLabel = '아침 식후',
  String? customTime,
  List<String> labels = const ['아침 약'],
  String? status,
  String? checkedAt,
}) => {
  'scheduleId': scheduleId,
  'slot': slot,
  'slotLabel': slotLabel,
  'customTime': customTime,
  'labels': labels,
  'status': status,
  'checkedAt': checkedAt,
};
