package com.planb.travel.ui.keyword

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.planb.travel.data.model.Keyword
import com.planb.travel.databinding.ActivityKeywordBinding
import com.planb.travel.databinding.ItemKeywordBinding
import com.planb.travel.ui.course.CourseResultActivity

class KeywordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityKeywordBinding
    private lateinit var adapter: KeywordsAdapter
    private val selectedKeywords = mutableListOf<Keyword>()

    private val keywordsList = listOf(
        Keyword("☕️", "#카페투어", "예쁘고 감성 넘치는 카페 탐방"),
        Keyword("🏃‍♂️", "#액티비티", "활동적이고 짜릿한 레저 체험"),
        Keyword("🧘", "#힐링", "여유롭고 편안하게 쉬어가는 여정"),
        Keyword("🏛️", "#역사탐방", "역사와 전통이 깃든 명소 탐험"),
        Keyword("🍕", "#맛집탐방", "현지인 추천 맛집과 먹거리 정복"),
        Keyword("📸", "#인생샷", "인스타 감성 가득한 포토존 찾기"),
        Keyword("🛍️", "#쇼핑", "지역 마켓부터 트렌디한 숍 쇼핑"),
        Keyword("🎨", "#예술/문화", "갤러리, 전시회, 공연 관람"),
        Keyword("🌃", "#야경", "아름다운 밤풍경과 야경 감상"),
        Keyword("🏕️", "#로컬체험", "전통시장, 골목길 등 지역 밀착 여행")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityKeywordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupListeners()
    }

    private fun setupRecyclerView() {
        adapter = KeywordsAdapter(keywordsList) { keyword ->
            toggleKeywordSelection(keyword)
        }
        binding.rvKeywords.layoutManager = GridLayoutManager(this, 2)
        binding.rvKeywords.adapter = adapter
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnGenerate.setOnClickListener {
            if (selectedKeywords.isNotEmpty()) {
                val tags = selectedKeywords.map { it.tag }.toTypedArray()
                val intent = Intent(this, CourseResultActivity::class.java).apply {
                    putExtra("keywords", tags)
                }
                startActivity(intent)
                finish()
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun toggleKeywordSelection(keyword: Keyword) {
        if (keyword.isSelected) {
            keyword.isSelected = false
            selectedKeywords.remove(keyword)
        } else {
            if (selectedKeywords.size >= 3) {
                Toast.makeText(this, "최대 3개까지 선택할 수 있습니다.", Toast.LENGTH_SHORT).show()
                return
            }
            keyword.isSelected = true
            selectedKeywords.add(keyword)
        }
        
        adapter.notifyItemChanged(keywordsList.indexOf(keyword))
        updateButtonState()
    }

    @SuppressLint("SetTextI18n")
    private fun updateButtonState() {
        val count = selectedKeywords.size
        if (count > 0) {
            binding.btnGenerate.isEnabled = true
            binding.btnGenerate.text = "코스 생성하기 ($count/3)"
        } else {
            binding.btnGenerate.isEnabled = false
            binding.btnGenerate.text = "키워드를 선택해 주세요"
        }
    }
}

class KeywordsAdapter(
    private val items: List<Keyword>,
    private val onItemClick: (Keyword) -> Unit
) : RecyclerView.Adapter<KeywordsAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemKeywordBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(private val binding: ItemKeywordBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(keyword: Keyword) {
            binding.tvEmoji.text = keyword.emoji
            binding.tvTag.text = keyword.tag
            binding.tvDescription.text = keyword.description
            binding.root.isSelected = keyword.isSelected

            binding.root.setOnClickListener {
                onItemClick(keyword)
            }
        }
    }
}
