package com.planb.travel.ui.detail

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.planb.travel.R
import com.planb.travel.databinding.BottomSheetPlaceDetailBinding
import com.planb.travel.data.model.TourPlace

class PlaceDetailBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetPlaceDetailBinding? = null
    private val binding get() = _binding!!

    private lateinit var place: TourPlace

    companion object {
        private const val ARG_PLACE = "arg_place"

        fun newInstance(place: TourPlace): PlaceDetailBottomSheet {
            val fragment = PlaceDetailBottomSheet()
            val args = Bundle().apply {
                putSerializable(ARG_PLACE, place)
            }
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            @Suppress("DEPRECATION")
            place = it.getSerializable(ARG_PLACE) as TourPlace
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetPlaceDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("SetTextI18n")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Bind data
        binding.tvDetailTitle.text = place.title
        binding.tvDetailCategory.text = place.categoryName
        binding.tvDetailAddress.text = place.address
        binding.tvDetailDistance.text = "${place.distance.toInt()}m"
        binding.tvDetailRating.text = "⭐ ${String.format("%.1f", place.rating)}"
        binding.tvDetailCoords.text = "위도: ${String.format("%.5f", place.latitude)} • 경도: ${String.format("%.5f", place.longitude)}"

        if (!place.imageUrl.isNullOrEmpty()) {
            Glide.with(this)
                .load(place.imageUrl)
                .centerCrop()
                .placeholder(android.R.drawable.ic_menu_gallery)
                .error(android.R.drawable.ic_menu_gallery)
                .into(binding.ivDetailPlace)
        } else {
            binding.ivDetailPlace.setImageResource(android.R.drawable.ic_menu_gallery)
        }

        binding.btnAddToCourse.setOnClickListener {
            Toast.makeText(context, "${place.title} 장소가 코스에 추가되었습니다.", Toast.LENGTH_SHORT).show()
            dismiss()
        }

        binding.btnNavigate.setOnClickListener {
            launchNavigation()
        }
    }

    private fun launchNavigation() {
        val lat = place.latitude
        val lng = place.longitude
        val title = Uri.encode(place.title)

        // Try opening KakaoMap first, then fallback to Google Maps app or browser
        val kakaoMapUri = Uri.parse("kakaomap://look?p=$lat,$lng")
        val kakaoIntent = Intent(Intent.ACTION_VIEW, kakaoMapUri)
        
        val googleNavUri = Uri.parse("google.navigation:q=$lat,$lng")
        val googleIntent = Intent(Intent.ACTION_VIEW, googleNavUri).apply {
            setPackage("com.google.android.apps.maps")
        }

        val webMapsUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lng")
        val webIntent = Intent(Intent.ACTION_VIEW, webMapsUri)

        val context = requireContext()
        val packageManager = context.packageManager

        try {
            if (kakaoIntent.resolveActivity(packageManager) != null) {
                startActivity(kakaoIntent)
            } else if (googleIntent.resolveActivity(packageManager) != null) {
                startActivity(googleIntent)
            } else {
                startActivity(webIntent)
            }
        } catch (e: Exception) {
            // Safe fallback to web intent
            startActivity(webIntent)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
