package kz.nikolay.vault

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextOverflow
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.room.Room
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

private val gold = Color(0xFFF1C377)
private val ink = Color(0xFF222224)
private val names = listOf("Основная работа","Кондитерка","Мясо и колбаса","Подработки")
private val tabs = listOf("Главная","История","Аналитика","Ещё")
private val ru = Locale.forLanguageTag("ru")
private fun YearMonth.label() = format(DateTimeFormatter.ofPattern("LLLL yyyy",ru)).replaceFirstChar { it.uppercase() }
private fun Long.cash() = "%,d".format(Locale.US,this).replace(',', ' ') + " ₸"

class MainActivity : ComponentActivity() {
    companion object { private var database: VaultDb? = null }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        val db = database ?: Room.databaseBuilder(applicationContext,VaultDb::class.java,"vault.db").build().also { database = it }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary=gold, surface=ink, background=ink)) {
                Vault(remember { db.ledger() })
            }
        }
    }
}

@Composable
private fun Vault(dao: Ledger) {
    val all by remember { dao.observe() }.collectAsState(initial=emptyList())
    var key by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(key)
    val rows = all.month(key)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableIntStateOf(-1) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    val prefs = LocalContext.current.getSharedPreferences("ui",0)
    var hidden by remember { mutableStateOf(prefs.getBoolean("hidden",false)) }
    fun toggle() { hidden = !hidden; prefs.edit().putBoolean("hidden",hidden).apply() }
    fun money(v:Long) = if(hidden) "••••" else v.cash()
    fun add(category:Int = -1) {
        val day = if(month == YearMonth.now()) LocalDate.now() else month.atDay(1)
        editing = Entry(0,day.toString(),category,0,0,"")
    }
    val scope = rememberCoroutineScope()
    BackHandler(tab != 0 && editing == null) { tab=0 }
    Box(Modifier.fillMaxSize().background(ink)) {
        if(tab == 0) {
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
                val w=maxWidth
                val h=maxHeight
                Image(painterResource(R.drawable.vault),null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
                @Composable fun slot(x:Int,y:Int,wide:Int,tall:Int,s:String,size:Int,accent:Boolean=false,action:(()->Unit)?=null) {
                    val width=w*(wide/852f)
                    val height=h*(tall/1846f)
                    val font=minOf(w.value*size/852f,h.value*size/1846f,width.value/(s.length.coerceAtLeast(1)*0.59f))
                    Box(Modifier.offset(w*(x/852f),h*(y/1846f)).size(width,height)
                        .then(if(action==null) Modifier else Modifier.clickable { action() }),contentAlignment=Alignment.Center) {
                        Text(s,color=if(accent) gold else Color(0xFFFFF6E8),fontSize=with(LocalDensity.current){font.dp.toSp()},
                            fontWeight=if(size>=40) FontWeight.Bold else FontWeight.Medium,maxLines=1)
                    }
                }
                slot(713,98,130,105,if(hidden) "◉" else "◎",60,true){toggle()}
                slot(100,202,652,55,"На руки за месяц",34)
                slot(40,252,772,107,money(rows.net()),92,true){toggle()}
                slot(210,351,432,72,month.label(),36){ key=YearMonth.now().toString() }
                slot(85,335,125,90,"‹",59){ key=month.minusMonths(1).toString() }
                slot(642,335,125,90,"›",59){ key=month.plusMonths(1).toString() }
                for(i in 0..3) {
                    val x=if(i%2==0) 77 else 474
                    val y=if(i<2) 466 else 1167
                    slot(x+103,y+8,195,70,if(i==0) "Основная" else names[i],25)
                    slot(x,y+67,300,56,money(rows.filter{it.category==i}.sumOf{it.income}),44)
                    slot(x-18,y-20,338,202,"",1){filter=i;tab=1}
                }
                val scale by animateFloatAsState(if(editing!=null) 0.94f else 1f,label="button")
                Box(Modifier.offset(w*0.37f,h*0.433f).size(w*0.26f,h*0.12f).scale(scale)
                    .clip(androidx.compose.foundation.shape.CircleShape).clickable { add() }
                    .background(if(editing!=null) gold.copy(alpha=.18f) else Color.Transparent))
                slot(326,920,200,53,"Добавить",31)
                for(i in 0..1) {
                    val x=if(i==0) 109 else 453
                    slot(x,1420,290,53,if(i==0) "Доходы" else "Расходы",33)
                    slot(x,1472,290,63,money(rows.sumOf{if(i==0) it.income else it.cost}),46)
                    slot(x,1415,290,130,"",1){filter=if(i==0) -1 else -2;tab=1}
                }
                tabs.forEachIndexed { i,t ->
                    slot(30+i*198,1730,198,54,t,28)
                    slot(30+i*198,1650,198,145,"",1){filter=-1;tab=i}
                }
            }
        } else Column(Modifier.safeDrawingPadding().fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            TextButton(onClick={tab=0}) { Text("‹  Главная") }
            Text(if(tab==1 && filter>=0) names[filter] else if(tab==1 && filter == -2) "Расходы" else tabs[tab],color=gold,fontSize=26.sp)
            if(tab!=3) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                TextButton(onClick={key=month.minusMonths(1).toString()}){Text("◀")}
                Text(month.label(),color=Color.White)
                TextButton(onClick={key=month.plusMonths(1).toString()}){Text("▶")}
            }
            val visible=rows.filter { when(filter){-1->true; -2->it.cost>0; else->it.category==filter} }
            when(tab) {
                1 -> {
                    Button(onClick={add(filter.coerceAtLeast(-1))},modifier=Modifier.fillMaxWidth()){Text("+ Добавить запись")}
                    if(visible.isEmpty()) Text("За этот месяц записей пока нет",color=Color.White)
                    LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        items(visible,key={it.id}) { item ->
                            Card(onClick={if(!hidden) editing=item},modifier=Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(15.dp)) {
                                    Text(LocalDate.parse(item.date).format(DateTimeFormatter.ofPattern("dd.MM"))+"   "+names[item.category],color=gold)
                                    Text("Доход "+money(item.income)+"   Расход "+money(item.cost))
                                    if(!hidden && item.note.isNotBlank()) Text(item.note)
                                }
                            }
                        }
                    }
                }
                2 -> Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("На руки  "+money(rows.net()),fontSize=23.sp,color=gold)
                    Text("Предыдущий месяц  "+money(all.month(month.minusMonths(1).toString()).net()),color=Color.White)
                    names.forEachIndexed { i,n ->
                        val group=rows.filter{it.category==i}
                        Spacer(Modifier.height(22.dp))
                        Text(n+"   "+money(group.net()),color=gold)
                        Text("Записей: "+group.size+"   Расходы: "+money(group.sumOf{it.cost}),color=Color.White)
                        LinearProgressIndicator(progress={if(hidden) 0f else group.sumOf{it.income}.toFloat()/rows.sumOf{it.income}.coerceAtLeast(1L)},modifier=Modifier.fillMaxWidth().padding(top=9.dp))
                    }
                }
                3 -> {
                    Button(onClick={toggle()}){Text(if(hidden) "Показать суммы" else "Скрыть суммы")}
                    Text("Записи хранятся только на этом устройстве. При удалении приложения они будут потеряны.",color=Color.White)
                }
            }
            if(tab==1 && hidden) TextButton(onClick={toggle()}){Text("Показать суммы для редактирования")}
        }
    }
    editing?.let { original ->
        Editor(original,filter == -2 && original.id == 0L,{editing=null},{item ->
            editing=null
            scope.launch { if(item==null) dao.remove(original) else { dao.save(item); key=item.date.take(7) } }
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Editor(item: Entry, expenseFirst: Boolean, close: () -> Unit, commit: (Entry?) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var category by rememberSaveable { mutableIntStateOf(item.category) }
    var date by remember { mutableStateOf(LocalDate.parse(item.date)) }
    var income by rememberSaveable { mutableLongStateOf(item.income) }
    var cost by rememberSaveable { mutableLongStateOf(item.cost) }
    var expense by rememberSaveable { mutableStateOf(expenseFirst || (item.cost > 0 && item.income == 0L)) }
    var replace by rememberSaveable { mutableStateOf(item.id != 0L) }
    var note by rememberSaveable { mutableStateOf(item.note) }
    var noteOpen by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val active = if (expense) cost else income
    val ready = category >= 0 && (income > 0 || cost > 0)
    val day = when (date) {
        LocalDate.now() -> "Сегодня"
        LocalDate.now().minusDays(1) -> "Вчера"
        else -> date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    }

    val face = CutCornerShape(7.dp)
    val ivory = Color(0xFFF5EFE3)
    val steel = Brush.linearGradient(listOf(Color(0xFF948D80),Color(0xFF494848),Color(0xFF78746D)))
    val brass = Brush.horizontalGradient(listOf(Color(0xFFB98B50),Color(0xFFFFDB98),Color(0xFFBD9153)))
    val plate = Brush.verticalGradient(listOf(Color(0xFF39393B),Color(0xFF242426)))
    val inset = Brush.verticalGradient(listOf(Color(0xFF161617),Color(0xFF262526)))
    val artwork = ImageBitmap.imageResource(R.drawable.vault)
    ModalBottomSheet(onDismissRequest = close, sheetState = sheet,
        shape = CutCornerShape(topStart=16.dp,topEnd=16.dp),
        containerColor = ink, contentColor = ivory, dragHandle = null) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val narrow = maxWidth < 365.dp
            val keyHeight = ((maxHeight - 255.dp)/4).coerceIn(44.dp,48.dp)
            Column(Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFF393839),ink,Color(0xFF19191A))))
                .verticalScroll(rememberScrollState()).padding(horizontal=14.dp).padding(bottom=8.dp)) {
                Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                    val mid = size.width/2
                    drawLine(steel,Offset(0f,1f),Offset(size.width,1f),1.dp.toPx())
                    for(sign in listOf(-1,1)) {
                        drawLine(brass,Offset(mid+sign*7.dp.toPx(),center.y),
                            Offset(mid+sign*42.dp.toPx(),center.y),1.dp.toPx())
                    }
                    drawCircle(gold,2.dp.toPx())
                }
                Row(Modifier.fillMaxWidth().height(44.dp),verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick={
                        DatePickerDialog(context,{_,y,m,d -> date=LocalDate.of(y,m+1,d)},
                            date.year,date.monthValue-1,date.dayOfMonth).show()
                    },contentPadding=PaddingValues(horizontal=4.dp)) {
                        Text(day,fontSize=13.sp)
                        Icon(Icons.Default.ArrowDropDown,"Изменить дату",Modifier.size(18.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    if(item.id != 0L) IconButton(onClick={confirm=true}) {
                        Icon(Icons.Default.Delete,"Удалить",Modifier.size(18.dp),tint=Color(0xFFF6ACA6))
                    }
                    TextButton(onClick={noteOpen=true},contentPadding=PaddingValues(horizontal=4.dp)) {
                        Text(if(note.isBlank()) "+ Заметка" else "Заметка ✓",fontSize=13.sp)
                    }
                    IconButton(onClick=close) { Icon(Icons.Default.Close,"Закрыть",Modifier.size(19.dp)) }
                }
                Row(Modifier.fillMaxWidth().clip(face).background(inset).border(1.dp,steel,face)) {
                    for (isCost in listOf(false,true)) {
                        val focused = expense == isCost
                        val amount = if(isCost) cost else income
                        Column(Modifier.weight(1f).heightIn(min=56.dp)
                            .semantics { selected=focused }.clickable {
                                if(!focused) { expense=isCost; replace=amount>0 }
                            }.drawBehind {
                                if(focused) drawLine(brass,Offset(10.dp.toPx(),size.height-2f),
                                    Offset(size.width-10.dp.toPx(),size.height-2f),2.dp.toPx())
                            }.padding(horizontal=10.dp,vertical=6.dp),
                            horizontalAlignment=Alignment.CenterHorizontally) {
                            Text(if(isCost) "Расход" else "Доход",color=if(focused) gold else Color.LightGray,
                                fontSize=12.sp,lineHeight=15.sp)
                            val emptyCost=isCost && !focused && cost==0L
                            Text(if(emptyCost) "+ Добавить" else amount.cash(),
                                fontSize=when {
                                    amount>=100000000L -> if(narrow) 12.sp else 14.sp
                                    amount>=1000000L || emptyCost -> 15.sp
                                    else -> 20.sp
                                },lineHeight=24.sp,fontWeight=FontWeight.SemiBold,maxLines=1,
                                color=if(focused) gold else ivory)
                        }
                        if(!isCost) Box(Modifier.align(Alignment.CenterVertically).width(1.dp).height(32.dp).background(steel))
                    }
                }
                Spacer(Modifier.height(5.dp))
                for (row in 0..1) Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    for(i in row*2..row*2+1) {
                        val chosen = category == i
                        Row(Modifier.weight(1f).heightIn(min=44.dp).semantics { selected=chosen }
                            .clickable { category=i }.padding(vertical=3.dp).clip(face)
                            .background(if(chosen) Color(0xFF514331) else Color.Transparent)
                            .then(if(chosen) Modifier else Modifier.background(plate))
                            .border(1.dp,if(chosen) brass else steel,face)
                            .padding(horizontal=if(narrow) 5.dp else 9.dp,vertical=7.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            // Reuse the four embossed emblems from the home screen artwork.
                            val origin = when(i) {
                                0 -> IntOffset(104,472)
                                1 -> IntOffset(500,472)
                                2 -> IntOffset(91,1177)
                                else -> IntOffset(512,1177)
                            }
                            Canvas(Modifier.size(if(narrow) 19.dp else 23.dp)) {
                                drawImage(artwork,srcOffset=origin,srcSize=IntSize(82,72),
                                    dstOffset=IntOffset(0,(size.height*.06f).toInt()),
                                    dstSize=IntSize(size.width.toInt(),(size.height*.88f).toInt()))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(names[i],fontSize=if(narrow) 12.sp else 13.sp,lineHeight=15.sp,
                                fontWeight=FontWeight.Medium,color=if(chosen) gold else ivory,
                                maxLines=2,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                Column(Modifier.fillMaxWidth().clip(face).background(inset).border(1.dp,steel,face)
                    .drawBehind {
                        for(i in 1..2) {
                            val x=size.width*i/3
                            drawLine(Color(0xFF494746),Offset(x,12f),Offset(x,size.height-12f))
                        }
                        for(i in 1..3) {
                            val y=size.height*i/4
                            drawLine(Color(0xFF494746),Offset(12f,y),Offset(size.width-12f,y))
                        }
                    }) {
                    for (keys in listOf(listOf("1","2","3"),listOf("4","5","6"),
                            listOf("7","8","9"),listOf("00","0","⌫"))) {
                        Row {
                            keys.forEach { key ->
                                Box(Modifier.weight(1f).height(keyHeight).clickable {
                                    val value = when {
                                        key=="⌫" -> active / 10
                                        replace -> key.toLong()
                                        else -> (active.toString()+key).toLong().takeIf { it<=9999999999L } ?: active
                                    }
                                    replace=false
                                    if(expense) cost=value else income=value
                                },contentAlignment=Alignment.Center) {
                                    Text(key,fontSize=if(key=="00") 17.sp else 20.sp,
                                        color=if(key.length>1 || key=="⌫") gold else ivory)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().heightIn(min=46.dp).clip(face)
                    .background(if(ready) brass else plate).border(1.dp,if(ready) brass else steel,face)
                    .clickable(enabled=ready) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        commit(Entry(item.id,date.toString(),category,income,cost,note.trim()))
                    }.padding(8.dp),contentAlignment=Alignment.Center) {
                    Text(when {
                        income+cost==0L -> "Введи сумму"
                        category<0 -> "Выбери категорию"
                        else -> "Сохранить   ·   "+(income-cost).cash()
                    },color=if(ready) ink else Color.LightGray,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                }
            }
        }
    }
    if(noteOpen) {
        var draft by remember { mutableStateOf(note) }
        AlertDialog(onDismissRequest={noteOpen=false},title={Text("Заметка")},
            text={OutlinedTextField(draft,{draft=it.take(250)},maxLines=4)},
            confirmButton={TextButton(onClick={note=draft;noteOpen=false}){Text("Готово")}},
            dismissButton={TextButton(onClick={noteOpen=false}){Text("Отмена")}})
    }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Удалить запись?")},
        confirmButton={TextButton(onClick={commit(null)}){Text("Удалить")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Отмена")}})
}
