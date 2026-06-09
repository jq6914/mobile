package com.planb.travel.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.planb.travel.R
import com.planb.travel.data.model.TourPlace
import com.planb.travel.databinding.FragmentMapBinding
import com.planb.travel.databinding.ItemPlaceHorizontalBinding
import com.planb.travel.ui.detail.PlaceDetailBottomSheet
import com.planb.travel.ui.keyword.KeywordActivity
import com.planb.travel.ui.main.SharedTravelViewModel

class MapFragment : Fragment(), OnMapReadyCallback {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val sharedViewModel: SharedTravelViewModel by activityViewModels()

    private var googleMap: GoogleMap? = null
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val markers = mutableListOf<Marker>()

    private lateinit var adapter: MapPlacesAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())

        // Initialize Map
        val mapFragment = childFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        setupRecyclerView()
        setupListeners()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        adapter = MapPlacesAdapter { place ->
            // On Card Click -> Focus Map on Place & show BottomSheet
            googleMap?.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(place.latitude, place.longitude),
                    16f
                )
            )
            showPlaceDetail(place)
        }
        binding.rvPlacesHorizontal.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvPlacesHorizontal.adapter = adapter
    }

    private fun setupListeners() {
        binding.btnAiRecommend.setOnClickListener {
            val intent = Intent(requireContext(), KeywordActivity::class.java)
            startActivity(intent)
        }
    }

    private fun observeViewModel() {
        sharedViewModel.nearbyPlaces.observe(viewLifecycleOwner) { places ->
            if (places != null) {
                binding.tvDiscoveredCount.text = "${places.size}개 장소 발견됨"
                adapter.submitList(places)
                updateMapMarkers(places)
            }
        }

        sharedViewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.mapProgressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        googleMap?.uiSettings?.isZoomControlsEnabled = true
        
        // Custom dark style for maps if needed (omitted for standard representation unless specified)
        
        enableMyLocation()

        // Observe location updates to center map once
        sharedViewModel.currentLocation.observe(viewLifecycleOwner) { coords ->
            val userLatLng = LatLng(coords.first, coords.second)
            googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(userLatLng, 15f))
        }

        googleMap?.setOnMarkerClickListener { marker ->
            val place = marker.tag as? TourPlace
            if (place != null) {
                showPlaceDetail(place)
                true
            } else {
                false
            }
        }
    }

    private fun showPlaceDetail(place: TourPlace) {
        val bottomSheet = PlaceDetailBottomSheet.newInstance(place)
        bottomSheet.show(childFragmentManager, "PlaceDetail")
    }

    @SuppressLint("MissingPermission")
    private fun enableMyLocation() {
        if (hasLocationPermission()) {
            googleMap?.isMyLocationEnabled = true
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    sharedViewModel.updateLocation(location.latitude, location.longitude)
                } else {
                    // Trigger with default center if GPS unavailable
                    sharedViewModel.fetchNearbyPlaces(37.5796, 126.9770)
                }
            }
        } else {
            // Default center if permission not granted
            sharedViewModel.fetchNearbyPlaces(37.5796, 126.9770)
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun updateMapMarkers(places: List<TourPlace>) {
        googleMap?.clear()
        markers.clear()

        places.forEach { place ->
            val latLng = LatLng(place.latitude, place.longitude)
            
            // Draw a custom icon showing category emoji
            val emoji = when (place.contentTypeId) {
                39 -> "☕️" // Restaurant/Cafe
                14 -> "🏛️" // Culture
                12 -> "📸" // Tour
                else -> "📍"
            }

            val markerOptions = MarkerOptions()
                .position(latLng)
                .title(place.title)
                .icon(createMarkerIcon(emoji))

            val marker = googleMap?.addMarker(markerOptions)
            if (marker != null) {
                marker.tag = place
                markers.add(marker)
            }
        }
    }

    // Helper to draw clean circular marker with category emoji dynamically
    private fun createMarkerIcon(emoji: String): BitmapDescriptor {
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Circle outline
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00D4FF") // Neon Cyan
            style = Paint.Style.FILL
        }
        canvas.drawCircle((size / 2).toFloat(), (size / 2).toFloat(), (size / 2).toFloat(), paint)

        // Inner circle
        paint.color = Color.parseColor("#12233F") // Midnight Blue
        canvas.drawCircle((size / 2).toFloat(), (size / 2).toFloat(), (size / 2 - 6).toFloat(), paint)

        // Emoji text
        paint.apply {
            color = Color.WHITE
            textSize = 42f
            textAlign = Paint.Align.CENTER
        }
        // Center vertically
        val textHeight = paint.descent() - paint.ascent()
        val textOffset = textHeight / 2 - paint.descent()
        canvas.drawText(emoji, (size / 2).toFloat(), (size / 2).toFloat() + textOffset, paint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

// Inner Adapter Class for Horizontal list
class MapPlacesAdapter(private val onItemClick: (TourPlace) -> Unit) :
    RecyclerView.Adapter<MapPlacesAdapter.ViewHolder>() {

    private var items = listOf<TourPlace>()

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<TourPlace>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemPlaceHorizontalBinding.inflate(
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

    inner class ViewHolder(private val binding: ItemPlaceHorizontalBinding) :
        RecyclerView.ViewHolder(binding.root) {

        @SuppressLint("SetTextI18n")
        fun bind(place: TourPlace) {
            binding.tvTitle.text = place.title
            binding.tvAddress.text = place.address
            binding.tvMeta.text = "${place.categoryName} · ${place.distance.toInt()}m · ⭐ ${String.format("%.1f", place.rating)}"

            if (!place.imageUrl.isNullOrEmpty()) {
                Glide.with(binding.root.context)
                    .load(place.imageUrl)
                    .centerCrop()
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery)
                    .into(binding.ivPlace)
            } else {
                binding.ivPlace.setImageResource(android.R.drawable.ic_menu_gallery)
            }

            binding.root.setOnClickListener {
                onItemClick(place)
            }
        }
    }
}
