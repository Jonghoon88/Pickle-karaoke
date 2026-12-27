package com.pickle.karaoke

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** 유튜브 썸네일을 아주 가벼운 LruCache + 백그라운드 스레드로 불러온다. 실패하면 기본 아이콘 유지. */
object ThumbLoader {
    private val cache = LruCache<String, Bitmap>(60)
    private val failed = HashSet<String>()
    private val executor = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())

    fun load(url: String, view: ImageView) {
        if (url.isBlank()) return
        val tag = url
        view.tag = tag
        cache.get(url)?.let {
            view.setImageBitmap(it)
            view.scaleType = ImageView.ScaleType.CENTER_CROP
            return
        }
        if (failed.contains(url)) return
        executor.execute {
            var bmp: Bitmap? = cache.get(url)
            if (bmp == null) {
                bmp = try {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5_000
                        readTimeout = 8_000
                        setRequestProperty("User-Agent", YouTubeSearchClient.USER_AGENT)
                    }
                    try {
                        val bytes = conn.inputStream.use { it.readBytes() }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } finally {
                        conn.disconnect()
                    }
                } catch (e: Exception) {
                    null
                }
                if (bmp != null) cache.put(url, bmp) else failed.add(url)
            }
            val result = bmp
            if (result != null) {
                main.post {
                    if (view.tag == tag) {
                        view.setImageBitmap(result)
                        view.scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                }
            }
        }
    }
}

class SearchResultAdapter(
    private val onPlay: (Song) -> Unit,
    private val onQueue: (Song) -> Unit,
) : RecyclerView.Adapter<SearchResultAdapter.VH>() {

    private var items: List<Song> = emptyList()

    fun submit(list: List<Song>) {
        items = list
        notifyDataSetChanged()
    }

    fun current(): List<Song> = items

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_search_result, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position])
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val ivThumb: ImageView = view.findViewById(R.id.ivThumb)
        val tvThumbKind: TextView = view.findViewById(R.id.tvThumbKind)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvSub: TextView = view.findViewById(R.id.tvSub)
        val btnPlayNow: TextView = view.findViewById(R.id.btnPlayNow)
        val btnAddQueue: TextView = view.findViewById(R.id.btnAddQueue)

        fun bind(song: Song) {
            tvTitle.text = song.title
            tvSub.text = song.subtitle().ifBlank { song.channel.ifBlank { "YouTube" } }
            ivThumb.setImageResource(R.drawable.ic_play)
            ivThumb.scaleType = ImageView.ScaleType.CENTER
            ivThumb.tag = null
            ThumbLoader.load(song.thumbnailUrl, ivThumb)
            when (SearchQuery.tagKind(song.tag)) {
                "tj" -> {
                    tvThumbKind.text = "TJ"
                    tvThumbKind.setBackgroundResource(R.drawable.bg_thumb_tj)
                    tvThumbKind.setTextColor(0xFF38BDF8.toInt())
                }
                "ky" -> {
                    tvThumbKind.text = "금영"
                    tvThumbKind.setBackgroundResource(R.drawable.bg_thumb_ky)
                    tvThumbKind.setTextColor(0xFFF59E0B.toInt())
                }
                "mr" -> {
                    tvThumbKind.text = "MR"
                    tvThumbKind.setBackgroundResource(R.drawable.bg_thumb_mr)
                    tvThumbKind.setTextColor(0xFF34D399.toInt())
                }
                else -> {
                    tvThumbKind.text = "YT"
                    tvThumbKind.setBackgroundResource(R.drawable.bg_badge_dark)
                    tvThumbKind.setTextColor(0xFF8B929E.toInt())
                }
            }
            btnPlayNow.setOnClickListener { onPlay(song) }
            btnAddQueue.setOnClickListener { onQueue(song) }
        }
    }
}

class SongRowAdapter(
    private val showIndex: Boolean,
    private val actionLabel: String,
    private val onAction: (Int, Song) -> Unit,
    private val onRemove: (Int, Song) -> Unit,
) : RecyclerView.Adapter<SongRowAdapter.VH>() {

    private var items: List<Song> = emptyList()

    fun submit(list: List<Song>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_song_row, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position], position)
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvIndex: TextView = view.findViewById(R.id.tvIndex)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvSub: TextView = view.findViewById(R.id.tvSub)
        val btnAction: TextView = view.findViewById(R.id.btnAction)
        val btnRemove: TextView = view.findViewById(R.id.btnRemove)

        fun bind(song: Song, position: Int) {
            if (showIndex) {
                tvIndex.visibility = View.VISIBLE
                tvIndex.text = (position + 1).toString()
            } else {
                tvIndex.visibility = View.GONE
            }
            tvTitle.text = song.title
            tvSub.text = song.subtitle().ifBlank { song.channel.ifBlank { "YouTube" } }
            btnAction.text = actionLabel
            btnAction.setOnClickListener { onAction(bindingAdapterPosition, song) }
            btnRemove.setOnClickListener { onRemove(bindingAdapterPosition, song) }
        }
    }
}
