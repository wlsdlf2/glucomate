import 'dart:convert';
import 'dart:math';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:path/path.dart' as p;
import 'package:sqflite_sqlcipher/sqflite.dart';

import 'outbox.dart';

/// 큐에 새로 넣을 기록
class NewOutboxItem {
  const NewOutboxItem({
    required this.userId,
    required this.kind,
    required this.clientRequestId,
    required this.body,
    required this.createdAt,
  });

  final int userId;
  final OutboxKind kind;
  final String clientRequestId;
  final Map<String, dynamic> body;
  final DateTime createdAt;
}

/// 못 보낸 기록을 기기에 보관하는 곳
abstract interface class OutboxStore {
  Future<List<OutboxItem>> all();

  Future<OutboxItem> add(NewOutboxItem item);

  Future<void> update(OutboxItem item);

  Future<void> remove(int id);

  /// 다른 계정으로 로그인했을 때 이전 사용자의 기록을 지운다
  Future<void> removeOtherUsers(int userId);

  /// 이 기기에서 마지막으로 로그인했던 사용자 (앱을 다시 켜도 남는다). 로그인 전 · 세션 만료 사이에 넣은 기록의 주인
  Future<int?> lastUserId();

  Future<void> saveLastUserId(int userId);
}

/// SQLCipher로 암호화한 기기 DB. 키는 처음 열 때 무작위 32바이트를 만들어 보안 저장소(키스토어 · 키체인)에 둔다
class SqlOutboxStore implements OutboxStore {
  SqlOutboxStore({this._storage = const FlutterSecureStorage()});

  static const _keyName = 'outbox_db_key';
  static const _table = 'outbox';
  static const _meta = 'outbox_meta';

  final FlutterSecureStorage _storage;
  Future<Database>? _db;

  Future<Database> get _database => _db ??= _open();

  Future<Database> _open() async {
    final key = await _key();
    final path = p.join(await getDatabasesPath(), 'outbox.db');
    return openDatabase(
      path,
      password: key,
      version: 2,
      onCreate: (db, version) async {
        await _createOutbox(db);
        await _createMeta(db);
      },
      onUpgrade: (db, from, to) async {
        if (from < 2) await _createMeta(db);
      },
    );
  }

  static Future<void> _createMeta(Database db) =>
      db.execute('create table $_meta (name text primary key, value integer not null)');

  static Future<void> _createOutbox(Database db) => db.execute('''
        create table $_table (
          id integer primary key autoincrement,
          user_id integer not null,
          kind text not null,
          client_request_id text not null unique,
          body text not null,
          created_at integer not null,
          attempts integer not null,
          next_attempt_at integer not null,
          state text not null,
          failure_code text
        )''');

  Future<String> _key() async {
    final existing = await _storage.read(key: _keyName);
    if (existing != null) return existing;
    final random = Random.secure();
    final key = base64Url.encode(List<int>.generate(32, (_) => random.nextInt(256)));
    await _storage.write(key: _keyName, value: key);
    return key;
  }

  @override
  Future<List<OutboxItem>> all() async {
    final rows = await (await _database).query(_table, orderBy: 'created_at, id');
    return rows.map(_fromRow).toList();
  }

  @override
  Future<OutboxItem> add(NewOutboxItem item) async {
    final db = await _database;
    final id = await db.insert(_table, {
      'user_id': item.userId,
      'kind': item.kind.name,
      'client_request_id': item.clientRequestId,
      'body': jsonEncode(item.body),
      'created_at': item.createdAt.millisecondsSinceEpoch,
      'attempts': 0,
      'next_attempt_at': item.createdAt.millisecondsSinceEpoch,
      'state': OutboxState.pending.name,
    });
    return OutboxItem(
      id: id,
      userId: item.userId,
      kind: item.kind,
      clientRequestId: item.clientRequestId,
      body: item.body,
      createdAt: item.createdAt,
      attempts: 0,
      nextAttemptAt: item.createdAt,
      state: OutboxState.pending,
    );
  }

  @override
  Future<void> update(OutboxItem item) async {
    await (await _database).update(
      _table,
      {
        'attempts': item.attempts,
        'next_attempt_at': item.nextAttemptAt.millisecondsSinceEpoch,
        'state': item.state.name,
        'failure_code': item.failureCode,
      },
      where: 'id = ?',
      whereArgs: [item.id],
    );
  }

  @override
  Future<void> remove(int id) async => (await _database).delete(_table, where: 'id = ?', whereArgs: [id]);

  @override
  Future<void> removeOtherUsers(int userId) async =>
      (await _database).delete(_table, where: 'user_id <> ?', whereArgs: [userId]);

  @override
  Future<int?> lastUserId() async {
    final rows = await (await _database).query(_meta, where: 'name = ?', whereArgs: ['last_user_id']);
    return rows.isEmpty ? null : rows.single['value']! as int;
  }

  @override
  Future<void> saveLastUserId(int userId) async => (await _database).insert(_meta, {
    'name': 'last_user_id',
    'value': userId,
  }, conflictAlgorithm: ConflictAlgorithm.replace);

  static OutboxItem _fromRow(Map<String, Object?> row) => OutboxItem(
    id: row['id']! as int,
    userId: row['user_id']! as int,
    kind: OutboxKind.values.byName(row['kind']! as String),
    clientRequestId: row['client_request_id']! as String,
    body: jsonDecode(row['body']! as String) as Map<String, dynamic>,
    createdAt: DateTime.fromMillisecondsSinceEpoch(row['created_at']! as int, isUtc: true),
    attempts: row['attempts']! as int,
    nextAttemptAt: DateTime.fromMillisecondsSinceEpoch(row['next_attempt_at']! as int, isUtc: true),
    state: OutboxState.values.byName(row['state']! as String),
    failureCode: row['failure_code'] as String?,
  );
}
