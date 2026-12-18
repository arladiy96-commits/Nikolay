package kz.nikolay.vault

import android.app.DatePickerDialog
import android.os.Bundle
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
        Editor(original,{editing=null},{item ->
            editing=null
            scope.launch { if(item==null) dao.remove(original) else { dao.save(item); key=item.date.take(7) } }
        })
    }
}

@Composable
private fun Editor(item:Entry,close:()->Unit,commit:(Entry?)->Unit) {
    var category by remember { mutableIntStateOf(item.category) }
    var date by remember { mutableStateOf(LocalDate.parse(item.date)) }
    var income by remember { mutableStateOf(if(item.income==0L) "" else item.income.toString()) }
    var cost by remember { mutableStateOf(if(item.cost==0L) "" else item.cost.toString()) }
    var note by remember { mutableStateOf(item.note) }
    var confirm by remember { mutableStateOf(false) }
    val context=LocalContext.current
    val a=income.toLongOrNull() ?: 0L
    val b=cost.toLongOrNull() ?: 0L
    AlertDialog(onDismissRequest=close,title={Text(if(item.id==0L)"Новая запись" else "Изменить запись",color=gold)},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()).imePadding(),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                names.forEachIndexed { i,n ->
                    FilterChip(selected=category==i,onClick={category=i},label={Text(n)},modifier=Modifier.fillMaxWidth())
                }
                TextButton(onClick={
                    DatePickerDialog(context,{_,y,m,d->date=LocalDate.of(y,m+1,d)},date.year,date.monthValue-1,date.dayOfMonth).show()
                }) { Text(date.format(DateTimeFormatter.ofPattern("dd MMMM yyyy",ru))) }
                val numeric=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number)
                OutlinedTextField(income,{income=it.filter{c->c in '0'..'9'}.take(10)},label={Text("Доход, ₸")},keyboardOptions=numeric,singleLine=true)
                OutlinedTextField(cost,{cost=it.filter{c->c in '0'..'9'}.take(10)},label={Text("Расходы, включая бензин")},keyboardOptions=numeric,singleLine=true)
                OutlinedTextField(note,{note=it.take(250)},label={Text("Заметка")},maxLines=3)
                Text("На руки  "+(a-b).cash(),color=gold)
                if(item.id!=0L) TextButton(onClick={if(confirm) commit(null) else confirm=true}){Text(if(confirm)"Подтвердить удаление" else "Удалить",color=Color(0xFFFFAD9F))}
            }
        },
        confirmButton={Button(enabled=category>=0 && a+b>0,onClick={commit(Entry(item.id,date.toString(),category,a,b,note.trim()))}){Text("Сохранить")}},
        dismissButton={TextButton(onClick=close){Text("Отмена")}})
}
