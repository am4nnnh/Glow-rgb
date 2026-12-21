package com.example.mrlightalt

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.graphics.*
import android.os.*
import android.view.*
import android.widget.*
import java.util.UUID
import kotlin.math.*

// Protocol decoded from MR Light: frame = BC cmd len payload... 55, written to FFF0/FFF3
val SVC: UUID = UUID.fromString("0000FFF0-0000-1000-8000-00805f9b34fb")
val CHR: UUID = UUID.fromString("0000FFF3-0000-1000-8000-00805f9b34fb")

fun frame(cmd: Int, vararg p: Int): ByteArray {
    val b = ByteArray(p.size + 4)
    b[0] = 0xBC.toByte(); b[1] = cmd.toByte(); b[2] = p.size.toByte()
    for (i in p.indices) b[3 + i] = p[i].toByte()
    b[b.size - 1] = 0x55
    return b
}
fun power(on: Boolean) = frame(1, if (on) 1 else 0)
fun lines(n: Int) = frame(2, n)
fun points(n: Int) = frame(3, n shr 8, n and 255)          // 8..300 LEDs
fun color(h: Int, s: Int) = frame(4, h shr 8, h and 255, s shr 8, s and 255, 0, 0) // h 0-360, s 0-1000
fun bright(v: Int) = frame(5, v shr 8, v and 255, 0, 0, 0, 0)                    // 3-1000
fun mode(i: Int) = frame(6, i / 255, i % 255)
fun dir(b: Boolean) = frame(7, if (b) 1 else 0)
fun speed(v: Int) = frame(8, v)

@SuppressLint("MissingPermission")
class Ble(private val ctx: Context, private val status: (String) -> Unit) {
    private val ui = Handler(Looper.getMainLooper())
    private val adapter = (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
    private var gatt: BluetoothGatt? = null
    private var ch: BluetoothGattCharacteristic? = null
    private val q = ArrayDeque<ByteArray>()
    private var busy = false

    fun scan(done: (List<Pair<BluetoothDevice, Boolean>>) -> Unit) {
        val sc = adapter?.bluetoothLeScanner ?: return status("Turn Bluetooth on")
        val found = LinkedHashMap<String, Pair<BluetoothDevice, Boolean>>()
        val cb = object : ScanCallback() {
            override fun onScanResult(t: Int, r: ScanResult) {
                val b = r.scanRecord?.bytes
                var hit = false
                if (b != null && b.isNotEmpty()) {
                    val l = b[0].toInt()
                    hit = l + 4 < b.size && b[l + 3].toInt() == 0x22 && b[l + 4].toInt() == 0x20
                }
                if (r.device.name != null || hit) found[r.device.address] = r.device to hit
            }
        }
        sc.startScan(cb); status("Scanning…")
        ui.postDelayed({ sc.stopScan(cb); done(found.values.sortedByDescending { it.second }) }, 6000)
    }

    fun connect(d: BluetoothDevice) {
        gatt?.close(); ch = null
        gatt = d.connectGatt(ctx, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, s: Int, n: Int) {
                if (n == BluetoothProfile.STATE_CONNECTED) g.discoverServices()
                else { ch = null; ui.post { status("Disconnected") } }
            }
            override fun onServicesDiscovered(g: BluetoothGatt, s: Int) {
                ch = g.getService(SVC)?.getCharacteristic(CHR)
                ui.post { status(if (ch != null) "Connected: ${d.name ?: d.address}" else "Light service not found") }
            }
            override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, s: Int) {
                ui.post { busy = false; pump() }
            }
        }, BluetoothDevice.TRANSPORT_LE)
    }

    fun send(b: ByteArray) { q.add(b); pump() }
    fun sendLatest(b: ByteArray) { if (q.size < 2) send(b) }   // drop frames if the link is busy

    private fun pump() {
        val c = ch ?: return; val g = gatt ?: return
        if (busy) return
        val b = q.removeFirstOrNull() ?: return
        busy = true
        if (Build.VERSION.SDK_INT >= 33) g.writeCharacteristic(c, b, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        else { @Suppress("DEPRECATION") run { c.value = b; g.writeCharacteristic(c) } }
        ui.postDelayed({ if (busy) { busy = false; pump() } }, 300)
    }
}

// Shape: tap to add corners; LEDs are spread evenly along the closed outline.
class ShapeView(c: Context) : View(c) {
    val pts = ArrayList<PointF>(); var n = 60; var cols = IntArray(0)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun star() { pts.clear(); for (k in 0 until 10) { val a = -PI / 2 + k * PI / 5; val r = if (k % 2 == 0) 1.0 else 0.4
        pts.add(PointF((0.5 + 0.45 * r * cos(a)).toFloat(), (0.5 + 0.45 * r * sin(a)).toFloat())) }; invalidate() }
    fun square() { pts.clear(); pts.add(PointF(.15f, .15f)); pts.add(PointF(.85f, .15f)); pts.add(PointF(.85f, .85f)); pts.add(PointF(.15f, .85f)); invalidate() }
    fun undo() { if (pts.isNotEmpty()) pts.removeAt(pts.size - 1); invalidate() }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) { pts.add(PointF(e.x / width, e.y / height)); invalidate() }
        return true
    }
    private fun positions(): List<PointF> {
        val m = pts.size; if (m < 2) return emptyList()
        val len = FloatArray(m) { hypot((pts[(it + 1) % m].x - pts[it].x) * width, (pts[(it + 1) % m].y - pts[it].y) * height) }
        val tot = len.sum(); val out = ArrayList<PointF>(); var s = 0; var acc = 0f
        for (i in 0 until n) {
            val d = tot * i / n
            while (s < m - 1 && acc + len[s] < d) { acc += len[s]; s++ }
            val f = if (len[s] > 0) (d - acc) / len[s] else 0f
            val a = pts[s]; val b = pts[(s + 1) % m]
            out.add(PointF((a.x + (b.x - a.x) * f) * width, (a.y + (b.y - a.y) * f) * height))
        }
        return out
    }
    override fun onDraw(cv: Canvas) {
        cv.drawColor(Color.rgb(18, 18, 24))
        p.color = Color.GRAY; p.strokeWidth = 2f
        for (i in pts.indices) { val a = pts[i]; val b = pts[(i + 1) % pts.size]; cv.drawLine(a.x * width, a.y * height, b.x * width, b.y * height, p) }
        positions().forEachIndexed { i, q -> p.color = if (i < cols.size) cols[i] else Color.WHITE; cv.drawCircle(q.x, q.y, 6f, p) }
    }
}

// Animation maths per LED: returns [hue 0-360, sat 0-1, value 0-1]
fun fx(a: Int, i: Int, n: Int, t: Float, h0: Float): FloatArray {
    val u = i / n.toFloat()
    return when (a) {
        1 -> floatArrayOf((t * 60 + u * 360) % 360, 1f, 1f)                                   // rainbow wave
        2 -> floatArrayOf(h0, 1f, 0.5f + 0.5f * sin(t * 2))                                    // breathe
        3 -> floatArrayOf(h0, 1f, max(0.05f, 1 - (((t * 0.5f - u) % 1f) + 1f) % 1f * 5))      // comet chase
        else -> { val r = ((i * 7919 + (t * 3).toInt() * 104729) % 100) / 100f; floatArrayOf(h0, 1f, if (r < 0.2f) 1f else 0.08f) } // twinkle
    }
}

class MainActivity : Activity() {
    private lateinit var ble: Ble
    private lateinit var shape: ShapeView
    private lateinit var st: TextView
    private val h = Handler(Looper.getMainLooper())
    private var hue = 0; private var sat = 1000; private var master = 1000
    private var anim = 0; private var t = 0f; private var lastH = -1; private var lastV = -1

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val perms = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        requestPermissions(perms, 1)
        st = TextView(this); st.text = "Not connected"
        ble = Ble(this) { st.text = it }
        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL; root.setPadding(32, 48, 32, 48)
        setContentView(ScrollView(this).also { it.addView(root) })
        root.addView(st)
        row(root, "Connect" to { connect() }, "On" to { ble.send(power(true)) }, "Off" to { ble.send(power(false)) })
        slider(root, "Hue", 0, 360, 0, true) { hue = it; ble.sendLatest(color(hue, sat)) }
        slider(root, "Saturation", 0, 1000, 1000, true) { sat = it; ble.sendLatest(color(hue, sat)) }
        slider(root, "Brightness", 3, 1000, 1000, true) { master = it; ble.sendLatest(bright(it)) }
        slider(root, "Built-in mode", 0, 100, 0, false) { ble.send(mode(it)) }
        slider(root, "Built-in speed", 1, 100, 50, false) { ble.send(speed(it)) }
        row(root, "Dir →" to { ble.send(dir(false)) }, "Dir ←" to { ble.send(dir(true)) })
        val ed = EditText(this); ed.hint = "LED count (8-300)"; ed.inputType = 2; root.addView(ed)
        row(root, "Set LED count" to { ed.text.toString().toIntOrNull()?.takeIf { it in 8..300 }?.let { ble.send(points(it)); shape.n = it; shape.invalidate() } })
        shape = ShapeView(this); shape.star()
        root.addView(shape, LinearLayout.LayoutParams(-1, 900))
        row(root, "Star" to { shape.star() }, "Square" to { shape.square() }, "Undo" to { shape.undo() }, "Clear" to { shape.pts.clear(); shape.invalidate() })
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("Animation: off", "Rainbow wave", "Breathe", "Comet chase", "Twinkle"))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { anim = pos; lastH = -1; lastV = -1 }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        root.addView(sp)
        h.post(object : Runnable { override fun run() { tick(); h.postDelayed(this, 80) } })
    }

    private fun tick() {
        if (anim == 0) { shape.cols = IntArray(0); shape.invalidate(); return }
        t += 0.08f; val n = shape.n; val h0 = hue.toFloat()
        shape.cols = IntArray(n) { Color.HSVToColor(fx(anim, it, n, t, h0)) }
        shape.invalidate()
        // The strip only accepts whole-strip colour, so it mirrors LED #1 of the preview.
        val f = fx(anim, 0, n, t, h0)
        val hh = f[0].toInt(); val v = (f[2] * master).toInt().coerceIn(3, 1000)
        if (hh != lastH) { ble.sendLatest(color(hh, (f[1] * 1000).toInt())); lastH = hh }
        if (v != lastV) { ble.sendLatest(bright(v)); lastV = v }
    }

    private fun connect() {
        ble.scan { list ->
            if (list.isEmpty()) { st.text = "No devices found"; return@scan }
            val names = list.map { (if (it.second) "★ " else "") + (it.first.name ?: "?") + "  " + it.first.address }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Pick your light (★ = matches MR Light)").setItems(names) { _, i -> ble.connect(list[i].first) }.show()
        }
    }

    private fun row(root: LinearLayout, vararg items: Pair<String, () -> Unit>) {
        val r = LinearLayout(this)
        for ((label, f) in items) r.addView(Button(this).also { b -> b.text = label; b.setOnClickListener { f() } }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(r)
    }

    private fun slider(root: LinearLayout, name: String, min: Int, max: Int, init: Int, live: Boolean, f: (Int) -> Unit) {
        val tv = TextView(this); tv.text = "$name: $init"; root.addView(tv)
        val sb = SeekBar(this); sb.max = max - min; sb.progress = init - min
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, u: Boolean) { tv.text = "$name: ${p + min}"; if (live && u) f(p + min) }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) { f(s.progress + min) }
        })
        root.addView(sb)
    }
}
