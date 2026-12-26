package com.kelsuita.starswish.sync

import com.kelsuita.starswish.data.CNY
import com.kelsuita.starswish.data.SavingsCurrencies
import com.kelsuita.starswish.data.currencyDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Locale

internal data class SnapshotAccountBalance(
    val id: Long,
    val name: String,
    val currency: String?,
    val cents: Long,
    val deleted: Boolean,
    val isInclude: Boolean = true,
    val isHidden: Boolean = false,
)

internal object SnapshotBalanceReader {
    private data class Property(val name: String, val type: Int, val offset: Int)
    private data class Entity(val id: Int, val name: String, val properties: List<Property>)
    private class Table(private val data: ByteArray, requestedPos: Int = -1) {
        private val pos: Int
        private val vtable: Int
        private val vtableSize: Int
        init {
            // A malformed snapshot must fail with a readable error, never an index crash.
            require(data.size >= 4) { "快照表数据过短" }
            pos = if (requestedPos >= 0) requestedPos else Constants.u32(data, 0).toInt()
            require(pos >= 0 && pos + 4 <= data.size) { "快照表位置越界" }
            vtable = pos - Constants.i32(data, pos)
            require(vtable >= 0 && vtable + 2 <= data.size) { "快照 vtable 越界" }
            vtableSize = Constants.u16(data, vtable)
            require(vtableSize >= 4 && vtable + vtableSize <= data.size) { "快照 vtable 越界" }
        }
        fun field(slot: Int): Int? {
            val entry = 4 + slot * 2
            if (entry + 2 > vtableSize) return null
            val offset = Constants.u16(data, vtable + entry)
            return if (offset == 0) null else pos + offset
        }
        /** Resolves a field pointer and proves [len] readable bytes before any scalar load. */
        private fun at(slot: Int, len: Int): Int? {
            val p = field(slot) ?: return null
            require(p >= 0 && p + len <= data.size) { "快照字段越界" }
            return p
        }
        fun bool(slot: Int): Boolean = at(slot, 1)?.let { data[it].toInt() != 0 } ?: false
        fun byte(slot: Int): Int = at(slot, 1)?.let { data[it].toInt() } ?: 0
        fun uint(slot: Int, default: Long = 0L): Long = at(slot, 4)?.let { Constants.u32(data, it) } ?: default
        fun int(slot: Int): Int = at(slot, 4)?.let { Constants.i32(data, it) } ?: 0
        fun long(slot: Int): Long = at(slot, 8)?.let { Constants.i64(data, it) } ?: 0L
        fun ushort(slot: Int): Int = at(slot, 2)?.let { Constants.u16(data, it) } ?: 0
        fun float(slot: Int): Float = at(slot, 4)?.let { Float.fromBits(Constants.i32(data, it)) } ?: 0f
        fun double(slot: Int): Double = at(slot, 8)?.let { Double.fromBits(Constants.i64(data, it)) } ?: 0.0
        fun string(slot: Int): String? = at(slot, 4)?.let { p ->
            val target = p + Constants.u32(data, p).toInt()
            require(target >= 0 && target + 4 <= data.size) { "快照字段越界" }
            val size = Constants.u32(data, target).toInt()
            require(size >= 0 && target + 4L + size <= data.size) { "快照字段越界" }
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(data, target + 4, size)).toString()
        }
        fun tables(slot: Int): List<Table> = at(slot, 4)?.let { p ->
            val target = p + Constants.u32(data, p).toInt()
            require(target >= 0 && target + 4 <= data.size) { "快照字段越界" }
            val size = Constants.u32(data, target).toInt()
            require(size in 0..100_000 && target + 4L + size * 4L <= data.size) { "快照字段越界" }
            (0 until size).map { index ->
                val element = target + 4 + index * 4
                Table(data, element + Constants.u32(data, element).toInt())
            }
        }.orEmpty()
    }

    suspend fun read(database: File): List<SnapshotAccountBalance> = withContext(Dispatchers.IO) {
        require(database.length() in 1..Constants.MAX_DATABASE_BYTES) { "数据库大小无效" }
        val entries = LmdbSnapshot.open(database).entries()
        val entities = readSchema(entries)
        val accounts = entities.values.singleOrNull { it.name == "AccountEntity" }
            ?: error("备份中未找到唯一的 AccountEntity")
        val details = entities.values.singleOrNull { it.name == "DetailEntity" }
            ?: error("备份中未找到唯一的 DetailEntity")
        val cycles = entities.values.singleOrNull { it.name == "CycleEntity" }
        val cycleRows = cycles?.let { readRows(entries, it) }.orEmpty()
        if (cycleRows.isNotEmpty()) throw SyncError("webdav.error_cycles")
        val accountRows = readRows(entries, accounts)
        val currencies = entities.values.singleOrNull { it.name == "CurrencyEntity" }
            ?.let { readRows(entries, it) }.orEmpty().associate { row ->
                val id = (row["id"] as Number).toLong()
                val code = (row["code"] as? String)?.trim()?.uppercase(Locale.ROOT)
                id to code?.takeIf { it in SavingsCurrencies }
            }
        val currencyById = accountRows.associate { row ->
            val id = (row["id"] as Number).toLong()
            val currencyId = (row["currency"] as? Number)?.toLong() ?: 0L
            id to if (currencyId == 0L) CNY else currencies[currencyId]
        }
        val centsById = currencyById.keys.associateWith { 0L }.toMutableMap()
        fun applyAmount(id: Long, raw: Any?, sign: Int) {
            if (id == 0L) return
            check(id in currencyById) { "明细指向不存在的账户 $id" }
            val currency = currencyById[id] ?: return
            centsById[id] = Math.addExact(centsById.getValue(id), Math.multiplyExact(amountCents(raw, currency), sign.toLong()))
        }
        for (row in readRows(entries, details)) {
            if (row["isDelete"] == true || row["isPre"] == true) continue
            val type = (row["detailType"] as? Number)?.toInt() ?: error("明细类型缺失")
            val source = (row["accountId"] as? Number)?.toLong() ?: 0L
            val destination = (row["account2Id"] as? Number)?.toLong() ?: 0L
            when (type) {
                1, 4 -> applyAmount(source, row["accountAmount"], 1)
                0 -> applyAmount(source, row["accountAmount"], -1)
                2, 3 -> {
                    applyAmount(source, row["accountAmount"], -1)
                    applyAmount(destination, row["accountAmount2"], 1)
                }
                else -> error("未支持的明细类型 $type，已停止同步")
            }
        }
        accountRows.mapNotNull { row ->
            if (row["isDelete"] == true) return@mapNotNull null
            val id = (row["id"] as Number).toLong()
            val name = (row["name"] as? String)?.takeIf(String::isNotBlank)
                ?: error("账户名称缺失")
            val isInclude = (row["isRecordNetAssets"] as? Boolean) ?: true
            val isHidden = (row["isHide"] as? Boolean) ?: false
            SnapshotAccountBalance(id, name, currencyById[id], centsById.getValue(id), false, isInclude, isHidden)
        }
    }

    private fun readSchema(entries: List<Pair<ByteArray, ByteArray>>): Map<Int, Entity> {
        val output = linkedMapOf<Int, Entity>()
        for ((key, value) in entries) {
            if (key.size != 8 || key.take(4).any { it != 0.toByte() } || key.all { it == 0.toByte() }) continue
            val table = Table(value)
            val id = table.uint(1).toInt()
            if (id.toLong() != Constants.u64be(key)) continue
            val name = table.string(3) ?: error("实体名称缺失")
            val props = table.tables(4).map { p ->
                val type = p.ushort(7)
                val offset = p.ushort(8)
                check(offset >= 4 && offset % 2 == 0) { "属性偏移无效：${p.string(6)}" }
                Property(p.string(6) ?: error("属性名称缺失"), type, offset)
            }
            output[id] = Entity(id, name, props)
        }
        check(output.isNotEmpty()) { "LMDB 模型表为空" }
        return output
    }

    private fun readRows(entries: List<Pair<ByteArray, ByteArray>>, entity: Entity): List<Map<String, Any?>> {
        val output = mutableListOf<Map<String, Any?>>()
        for ((key, value) in entries) {
            if (key.size != 8) continue
            val prefix = Constants.u32be(key)
            if ((prefix and 0xff000000L) != 0x18000000L || prefix % 4L != 0L) continue
            if ((prefix - 0x18000000L) / 4L != entity.id.toLong()) continue
            val table = Table(value)
            val row = entity.properties.associate { property ->
                val slot = (property.offset - 4) / 2
                property.name to readValue(table, slot, property.type)
            }
            check((row["id"] as? Number)?.toLong() == Constants.u32be(key, 4)) { "${entity.name} 记录 ID 与 LMDB 键不一致" }
            output += row
        }
        return output
    }

    private fun readValue(table: Table, slot: Int, type: Int): Any? = when (type) {
        1 -> table.bool(slot)
        2 -> table.byte(slot)
        3, 4 -> table.ushort(slot)
        5 -> table.int(slot)
        // ObjectBox stores a ToOne relation (11) inline as an unsigned 64-bit target id; the
        // account/detail links rely on it, so it must be read rather than skipped.
        6, 10, 11, 12 -> table.long(slot)
        7 -> table.float(slot)
        8 -> table.double(slot)
        9 -> table.string(slot)
        // A byte array is never consumed here, and hex-encoding a blob up to the 16 MB field cap
        // would build a string several times that size one formatted byte at a time, so it is
        // skipped like the other unused types.
        23 -> null
        // Relations and other ObjectBox-only types are irrelevant here; skipping them keeps a
        // backup readable when the schema grows a property this reader does not consume.
        else -> null
    }

    private fun amountCents(raw: Any?, currency: String): Long {
        val number = when (raw) {
            is Number -> raw.toString().toBigDecimal()
            is String -> raw.toBigDecimalOrNull() ?: error("金额数据无效")
            else -> error("金额字段缺失")
        }
        return number.movePointRight(currencyDigits(currency)).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
    }

    private object Constants {
        const val MAX_DATABASE_BYTES = 64L * 1024 * 1024
        fun u16(b: ByteArray, p: Int) = (b[p].toInt() and 255) or ((b[p + 1].toInt() and 255) shl 8)
        fun u32(b: ByteArray, p: Int) = (u16(b, p).toLong() or (u16(b, p + 2).toLong() shl 16))
        fun i32(b: ByteArray, p: Int) = u32(b, p).toInt()
        // Assembled byte by byte: one import reads tens of thousands of properties, and a
        // ByteBuffer wrapper per call is a fresh allocation each time.
        fun i64(b: ByteArray, p: Int): Long {
            var value = 0L
            for (index in 7 downTo 0) value = (value shl 8) or (b[p + index].toLong() and 255)
            return value
        }
        fun u32be(b: ByteArray, p: Int = 0) = ((b[p].toLong() and 255) shl 24) or ((b[p + 1].toLong() and 255) shl 16) or
            ((b[p + 2].toLong() and 255) shl 8) or (b[p + 3].toLong() and 255)
        fun u64be(b: ByteArray) = b.fold(0L) { acc, byte -> (acc shl 8) or (byte.toLong() and 255) }
    }
}
