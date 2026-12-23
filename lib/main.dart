import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

void main() => runApp(const MaterialApp(debugShowCheckedModeBanner: false, home: XadichaApp()));

class XadichaApp extends StatefulWidget {
  const XadichaApp({super.key});
  @override
  State<XadichaApp> createState() => _XadichaAppState();
}

class _XadichaAppState extends State<XadichaApp> {
  final TextEditingController _msgCtrl = TextEditingController();
  final List<Map<String, String>> _chat = [
    {'role': 'ai', 'text': 'Salom! Men XADICHA AI — serversiz, telefoningizda ishlaydigan shaxsiy yordamchingizman. Yuqoridagi ⚙️ tugmasini bosib gsk_ kalitingizni kiriting.'}
  ];
  String _apiKey = '';
  bool _loading = false;

  Future<void> _sendMessage() async {
    final text = _msgCtrl.text.trim();
    if (text.isEmpty) return;
    if (_apiKey.isEmpty) { _openSettings(); return; }
    setState(() { _chat.add({'role': 'user', 'text': text}); _msgCtrl.clear(); _loading = true; });
    try {
      final res = await http.post(
        Uri.parse('https://groq.com'),
        headers: {'Content-Type': 'application/json', 'Authorization': 'Bearer $_apiKey'},
        body: jsonEncode({
          'model': 'llama-3.3-70b-versatile',
          'messages': [
            {'role': 'system', 'content': 'Sen XADICHA AI — foydalanuvchining eng aqlli, o\'zbek tilida aniq va qisqa javob beruvchi shaxsiy yordamchisisiz.'},
            {'role': 'user', 'content': text}
          ]
        }),
      );
      final data = jsonDecode(utf8.decode(res.bodyBytes));
      final reply = data['choices']?[0]?['message']?['content'] ?? 'Xatolik: ${res.body}';
      setState(() => _chat.add({'role': 'ai', 'text': reply}));
    } catch (e) {
      setState(() => _chat.add({'role': 'ai', 'text': 'Aloqa xatosi: $e'}));
    } finally {
      setState(() => _loading = false);
    }
  }

  void _openSettings() {
    final keyCtrl = TextEditingController(text: _apiKey);
    showDialog(
      context: context,
      builder: (_) => AlertDialog(
        backgroundColor: const Color(0xFF161324),
        title: const Text('XADICHA API Kalit', style: TextStyle(color: Colors.white)),
        content: TextField(
          controller: keyCtrl,
          style: const TextStyle(color: Colors.white),
          decoration: const InputDecoration(hintText: 'gsk_... kalitni joylashtiring', hintStyle: TextStyle(color: Colors.grey)),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('BEKOR QILISH')),
          ElevatedButton(
            style: ElevatedButton.styleFrom(backgroundColor: const Color(0xFF8B5CF6)),
            onPressed: () { setState(() => _apiKey = keyCtrl.text.trim()); Navigator.pop(context); },
            child: const Text('SAQLASH', style: TextStyle(color: Colors.white)),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFF09070E),
      appBar: AppBar(
        backgroundColor: const Color(0xFF13101C),
        title: const Text('XADICHA AI', style: TextStyle(color: Color(0xFFE2E8F0), fontWeight: FontWeight.bold)),
        actions: [IconButton(icon: const Icon(Icons.settings, color: Color(0xFFC084FC)), onPressed: _openSettings)],
      ),
      body: Column(
        children: [
          Expanded(
            child: ListView.builder(
              padding: const EdgeInsets.all(16),
              itemCount: _chat.length,
              itemBuilder: (_, i) {
                final isUser = _chat[i]['role'] == 'user';
                return Align(
                  alignment: isUser ? Alignment.centerRight : Alignment.centerLeft,
                  child: Container(
                    margin: const EdgeInsets.only(bottom: 10),
                    padding: const EdgeInsets.all(14),
                    decoration: BoxDecoration(color: isUser ? const Color(0xFF7C3AED) : const Color(0xFF1E1B2E), borderRadius: BorderRadius.circular(14)),
                    child: Text(_chat[i]['text']!, style: const TextStyle(color: Colors.white, fontSize: 15)),
                  ),
                );
              },
            ),
          ),
          if (_loading) const LinearProgressIndicator(color: Color(0xFF8B5CF6)),
          Padding(
            padding: const EdgeInsets.all(12),
            child: Row(
              children: [
                Expanded(
                  child: TextField(
                    controller: _msgCtrl,
                    style: const TextStyle(color: Colors.white),
                    decoration: InputDecoration(
                      hintText: 'Savolingizni yozing...',
                      hintStyle: const TextStyle(color: Colors.grey),
                      filled: true,
                      fillColor: const Color(0xFF13101C),
                      border: OutlineInputBorder(borderRadius: BorderRadius.circular(24), borderSide: BorderSide.none),
                    ),
                    onSubmitted: (_) => _sendMessage(),
                  ),
                ),
                const SizedBox(width: 8),
                CircleAvatar(backgroundColor: const Color(0xFF8B5CF6), child: IconButton(icon: const Icon(Icons.send, color: Colors.white), onPressed: _sendMessage)),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
