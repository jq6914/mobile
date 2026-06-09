package com.planb.travel.ui.list

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.planb.travel.R
import com.planb.travel.data.model.TourPlace
import com.planb.travel.databinding.FragmentListBinding
import com.planb.travel.databinding.ItemPlaceVerticalBinding
import com.planb.travel.ui.detail.PlaceDetailBottomSheet
import com.planb.travel.ui.main.SharedTravelViewModel

class ListFragment : Fragment() {

    private var _binding: FragmentListBinding? = null
    private val binding get() = _binding!!

    private val sharedViewModel: SharedTravelViewModel by activityViewModels()
    private lateinit var adapter: ListPlacesAdapter
    private var allPlaces = listOf<TourPlace>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupChipFilters()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        adapter = ListPlacesAdapter { place ->
            val bottomSheet = PlaceDetailBottomSheet.newInstance(place)
            bottomSheet.show(childFragmentManager, "PlaceDetail")
        }
        binding.rvPlacesVertical.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPlacesVertical.adapter = adapter
    }

    private fun setupChipFilters() {
        binding.cgCategories.setOnCheckedStateChangeListener { _, checkedIds ->
            filterPlaces(checkedIds.firstOrNull())
        }
    }

    private fun observeViewModel() {
        sharedViewModel.nearbyPlaces.observe(viewLifecycleOwner) { places ->
            if (places != null) {
                allPlaces = places
                // Refresh list with current active filter
                filterPlaces(binding.cgCategories.checkedChipId)
            }
        }

        sharedViewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.listProgressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }
    }

    private fun filterPlaces(checkedChipId: Int?) {
        if (allPlaces.isEmpty()) {
            adapter.submitList(emptyList())
            return
        }

        val filtered = when (checkedChipId) {
            R.id.chip_history -> allPlaces.filter { 
                it.contentTypeId == 14 || 
                it.contentTypeId == 12 && (it.title.contains("궁") || it.title.contains("마을") || it.title.contains("역사")) 
            }
            R.id.chip_cafe -> allPlaces.filter { 
                it.contentTypeId == 39 && (it.title.contains("카페") || it.title.contains("커피") || it.title.contains("Cafe") || it.title.contains("거리")) 
            }
            R.id.chip_food -> allPlaces.filter { 
                it.contentTypeId == 39 && !(it.title.contains("카페") || it.title.contains("커피")) 
            }
            R.id.chip_nature -> allPlaces.filter { 
                it.contentTypeId == 12 && (it.title.contains("산") || it.title.contains("공원") || it.title.contains("길") || it.title.contains("천")) 
            }
            R.id.chip_tour -> allPlaces.filter { 
                it.contentTypeId == 12 
            }
            else -> allPlaces // R.id.chip_all or null
        }

        adapter.submitList(filtered.sortedBy { it.distance })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

// Inner Adapter Class for Vertical list
class ListPlacesAdapter(private val onItemClick: (TourPlace) -> Unit) :
    RecyclerView.Adapter<ListPlacesAdapter.ViewHolder>() {

    private var items = listOf<TourPlace>()

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<TourPlace>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemPlaceVerticalBinding.inflate(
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

    inner class ViewHolder(private val binding: ItemPlaceVerticalBinding) :
        RecyclerView.ViewHolder(binding.root) {

        @SuppressLint("SetTextI18n")
        fun bind(place: TourPlace) {
            binding.tvTitleVertical.text = place.title
            binding.tvAddressVertical.text = place.address
            binding.tvMetaVertical.text = "${place.categoryName} · ${place.distance.toInt()}m · ⭐ ${String.format("%.1f", place.rating)}"

            if (!place.imageUrl.isNullOrEmpty()) {
                Glide.with(binding.root.context)
                    .load(place.imageUrl)
                    .centerCrop()
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery)
                    .into(binding.ivPlaceVertical)
            } else {
                binding.ivPlaceVertical.setImageResource(android.R.drawable.ic_menu_gallery)
            }

            binding.root.setOnClickListener {
                onItemClick(place)
            }
        }
    }
}
