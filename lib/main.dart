import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

const endpoint = String.fromEnvironment('OMNIA_CHAT_URL',
    defaultValue: 'https://omnia-core.onrender.com/chat');

void main() => runApp(const XadichaApp());

class XadichaApp extends StatelessWidget {
  const XadichaApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'XADICHA AI', debugShowCheckedModeBanner: false,
    theme: ThemeData.dark().copyWith(
      scaffoldBackgroundColor: const Color(0xFF09070E),
      colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF8B5CF6), brightness: Brightness.dark)),
    home: const ChatPage());
}

class ChatPage extends StatefulWidget {
  const ChatPage({super.key});
  @override
  State<ChatPage> createState() => _ChatPageState();
}

class _ChatPageState extends State<ChatPage> {
  final input = TextEditingController();
  final scroll = ScrollController();
  final messages = <Map<String, String>>[
    {'role':'ai','text':'Assalomu alaykum! Men XADICHA AI. Savolingizni yozing.'}
  ];
  bool busy = false, remember = false;
  String agent = 'general';

  Future<void> send() async {
    final prompt = input.text.trim();
    if (prompt.isEmpty || busy) return;
    setState(() { messages.add({'role':'user','text':prompt}); input.clear(); busy=true; });
    down();
    try {
      final res = await http.post(Uri.parse(endpoint),
        headers: const {'Content-Type':'application/json'},
        body: jsonEncode({'message':prompt,'agent':agent,'remember':remember,'module_ids':<String>[]}))
        .timeout(const Duration(seconds:100));
      if (res.statusCode < 200 || res.statusCode >= 300) {
        throw Exception('Server HTTP ' + res.statusCode.toString());
      }
      final data = jsonDecode(utf8.decode(res.bodyBytes));
      if (data is! Map || data['answer'] is! String) {
        throw const FormatException('Server javobi noto‘g‘ri formatda.');
      }
      if (!mounted) return;
      setState(() => messages.add({'role':'ai','text':data['answer'] as String}));
    } catch (e) {
      if (!mounted) return;
      setState(() => messages.add({'role':'ai','text':'Ulanish xatosi: ' + e.toString()}));
    } finally {
      if (mounted) { setState(() => busy=false); down(); }
    }
  }

  void down() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (scroll.hasClients) scroll.animateTo(scroll.position.maxScrollExtent,
        duration: const Duration(milliseconds:200), curve: Curves.easeOut);
    });
  }

  @override
  void dispose() { input.dispose(); scroll.dispose(); super.dispose(); }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(backgroundColor: const Color(0xFF13101C),
      title: const Column(crossAxisAlignment:CrossAxisAlignment.start, children:[
        Text('XADICHA AI',style:TextStyle(fontWeight:FontWeight.bold)),
        Text('OMNIA shaxsiy yordamchi',style:TextStyle(fontSize:11,color:Colors.white60))]),
      actions:[IconButton(onPressed: settings, icon:const Icon(Icons.tune,color:Color(0xFFC084FC)))]),
    body:Column(children:[
      Expanded(child:ListView.builder(controller:scroll,padding:const EdgeInsets.all(14),
        itemCount:messages.length,itemBuilder:(context,i){
          final user=messages[i]['role']=='user';
          return Align(alignment:user?Alignment.centerRight:Alignment.centerLeft,
            child:Container(constraints:BoxConstraints(maxWidth:MediaQuery.of(context).size.width*.86),
              margin:const EdgeInsets.only(bottom:10),padding:const EdgeInsets.all(14),
              decoration:BoxDecoration(color:user?const Color(0xFF6D28D9):const Color(0xFF1E1B2E),
                borderRadius:BorderRadius.circular(16)),
              child:SelectableText(messages[i]['text']!,style:const TextStyle(color:Colors.white,height:1.4))));
        })),
      if(busy) const LinearProgressIndicator(color:Color(0xFFC084FC)),
      SafeArea(top:false,child:Padding(padding:const EdgeInsets.all(12),child:Row(children:[
        Expanded(child:TextField(controller:input,minLines:1,maxLines:5,
          textInputAction:TextInputAction.send,onSubmitted:(_)=>send(),
          decoration:InputDecoration(hintText:'Savolingizni yozing…',filled:true,
            fillColor:const Color(0xFF171321),
            border:OutlineInputBorder(borderRadius:BorderRadius.circular(24))))),
        const SizedBox(width:8),
        CircleAvatar(backgroundColor:const Color(0xFF8B5CF6),
          child:IconButton(onPressed:busy?null:send,icon:const Icon(Icons.send,color:Colors.white)))
      ])))
    ]));

  void settings() => showModalBottomSheet<void>(context:context,
    backgroundColor:const Color(0xFF171321),
    builder:(context)=>StatefulBuilder(builder:(context,refresh)=>SafeArea(
      child:Padding(padding:const EdgeInsets.all(20),child:Column(mainAxisSize:MainAxisSize.min,
        crossAxisAlignment:CrossAxisAlignment.start,children:[
          const Text('XADICHA sozlamalari',style:TextStyle(fontSize:18,fontWeight:FontWeight.bold)),
          const SizedBox(height:12),const Text('Mutaxassis yo‘nalishi'),
          DropdownButton<String>(value:agent,isExpanded:true,
            items:const [
              DropdownMenuItem(value:'general',child:Text('Umumiy yordamchi')),
              DropdownMenuItem(value:'research',child:Text('Tadqiqotchi')),
              DropdownMenuItem(value:'planner',child:Text('Rejalashtiruvchi')),
              DropdownMenuItem(value:'coding',child:Text('Dasturchi')),
              DropdownMenuItem(value:'business',child:Text('Biznes tahlilchi')),
              DropdownMenuItem(value:'finance',child:Text('Moliya tahlilchisi')),
              DropdownMenuItem(value:'cyber',child:Text('Kiberxavfsizlik'))],
            onChanged:(v){if(v!=null)setState(()=>agent=v);refresh((){});}),
          SwitchListTile(contentPadding:EdgeInsets.zero,title:const Text('Suhbatni server xotirasiga saqlash'),
            value:remember,onChanged:(v){setState(()=>remember=v);refresh((){});}),
          const Text('API kaliti ilovada saqlanmaydi; provayder kaliti serverda sozlanadi.',
            style:TextStyle(color:Colors.white60,fontSize:12))
        ])))));
}
