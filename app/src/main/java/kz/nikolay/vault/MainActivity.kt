package kz.nikolay.vault

import android.app.DatePickerDialog
import android.os.Bundle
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

    ModalBottomSheet(onDismissRequest = close, sheetState = sheet,
        containerColor = ink, contentColor = Color.White, dragHandle = null) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val narrow = maxWidth < 365.dp
            val compact = maxHeight < 680.dp
            val gap = if (compact) 5.dp else 8.dp
            val keyHeight = ((maxHeight - 328.dp) / 4).coerceIn(46.dp,65.dp)
            val shape = RoundedCornerShape(14.dp)
            Column(Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFF323235),Color(0xFF19191B))))
                .verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=10.dp),
                verticalArrangement=Arrangement.spacedBy(gap)) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(38.dp,4.dp)
                    .background(Color(0xFF777675),shape))
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick={
                        DatePickerDialog(context,{_,y,m,d -> date=LocalDate.of(y,m+1,d)},
                            date.year,date.monthValue-1,date.dayOfMonth).show()
                    }) {
                        Text(day)
                        Icon(Icons.Default.ArrowDropDown,"Изменить дату")
                    }
                    Spacer(Modifier.weight(1f))
                    if(item.id != 0L) IconButton(onClick={confirm=true}) {
                        Icon(Icons.Default.Delete,"Удалить",tint=Color(0xFFF6ACA6))
                    }
                    TextButton(onClick={noteOpen=true}) {
                        Text(if(note.isBlank()) "+ Заметка" else "Заметка ✓")
                    }
                    IconButton(onClick=close) { Icon(Icons.Default.Close,"Закрыть") }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                    for (isCost in listOf(false,true)) {
                        val selected = expense == isCost
                        val amount = if(isCost) cost else income
                        val title = if(isCost) "Расход" else "Доход"
                        Column(Modifier.weight(1f).clip(shape)
                            .background(if(selected) Color(0xFF463F36) else ink)
                            .border(1.dp,if(selected) gold else Color(0xFF4C4C50),shape)
                            .clickable {
                                if(!selected) { expense=isCost; replace=amount>0 }
                            }.padding(10.dp)) {
                            Text(title,color=if(selected) gold else Color.LightGray,fontSize=13.sp)
                            Text(if(isCost && !selected && cost==0L) "+ Добавить" else amount.cash(),
                                fontSize=when {
                                    amount>=100000000L -> 14.sp
                                    amount>=1000000L || isCost && !selected && cost==0L -> 18.sp
                                    else -> 24.sp
                                },fontWeight=FontWeight.Bold,maxLines=1,
                                color=if(selected) gold else Color.White)
                        }
                    }
                }
                for (row in 0..1) Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                    for(i in row*2..row*2+1) {
                        val chosen = category == i
                        Box(Modifier.weight(1f).height(48.dp).clip(shape)
                            .background(if(chosen) gold else Color(0xFF39393C))
                            .clickable { category=i },contentAlignment=Alignment.Center) {
                            Text(names[i],fontSize=if(narrow) 13.sp else 15.sp,
                                fontWeight=FontWeight.SemiBold,color=if(chosen) ink else Color.White,
                                maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
                for (keys in listOf(listOf("1","2","3"),listOf("4","5","6"),
                        listOf("7","8","9"),listOf("00","0","⌫"))) {
                    Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                        keys.forEach { key ->
                            Box(Modifier.weight(1f).height(keyHeight).clip(shape)
                                .background(Color(0xFF303033)).clickable {
                                    val value = when {
                                        key=="⌫" -> active / 10
                                        replace -> key.toLong()
                                        else -> (active.toString()+key).toLong().takeIf { it<=9999999999L } ?: active
                                    }
                                    replace=false
                                    if(expense) cost=value else income=value
                                },contentAlignment=Alignment.Center) {
                                Text(key,fontSize=24.sp,color=if(key=="⌫") gold else Color.White)
                            }
                        }
                    }
                }
                Button(onClick={
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    commit(Entry(item.id,date.toString(),category,income,cost,note.trim()))
                },enabled=ready,modifier=Modifier.fillMaxWidth().height(55.dp),shape=shape,
                    colors=ButtonDefaults.buttonColors(disabledContentColor=Color.LightGray)) {
                    Text(when {
                        income+cost==0L -> "Введи сумму"
                        category<0 -> "Выбери категорию"
                        else -> "Сохранить   ·   "+(income-cost).cash()
                    },fontSize=16.sp,fontWeight=FontWeight.Bold)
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
