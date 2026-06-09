package com.planb.travel.ui.course

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import com.planb.travel.R
import com.planb.travel.data.model.TourPlace
import com.planb.travel.data.repository.TourRepository
import com.planb.travel.databinding.ActivityCourseResultBinding
import com.planb.travel.databinding.ItemRouteStepBinding
import com.planb.travel.ui.detail.PlaceDetailBottomSheet
import com.planb.travel.ui.keyword.KeywordActivity
import com.planb.travel.ui.main.MainActivity

class CourseResultActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityCourseResultBinding
    private val viewModel: CourseViewModel by viewModels()

    private var googleMap: GoogleMap? = null
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val repository = TourRepository()
    
    private lateinit var adapter: RouteStepsAdapter
    private var selectedKeywords = listOf<String>()
    private var currentPlaces = listOf<TourPlace>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCourseResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        
        // Retrieve tags passed from KeywordActivity
        selectedKeywords = intent.getStringArrayExtra("keywords")?.toList() ?: emptyList()
        binding.tvSelectedTags.text = selectedKeywords.joinToString(" ")

        setupRecyclerView()
        setupListeners()
        
        // Initialize Map
        val mapFragment = supportFragmentManager.findFragmentById(R.id.route_map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        observeViewModel()
        loadNearbyPlacesAndGenerateCourse()
    }

    private fun setupRecyclerView() {
        adapter = RouteStepsAdapter { step ->
            showPlaceDetail(step.place)
        }
        binding.rvRouteSteps.layoutManager = LinearLayoutManager(this)
        binding.rvRouteSteps.adapter = adapter
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnRecreate.setOnClickListener {
            val intent = Intent(this, KeywordActivity::class.java)
            startActivity(intent)
            finish()
        }

        binding.btnComplete.setOnClickListener {
            Toast.makeText(this, "코스가 마이페이지에 저장되었습니다.", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
            finish()
        }
    }

    private fun observeViewModel() {
        viewModel.courseResult.observe(this) { state ->
            when (state) {
                is CourseUiState.Loading -> {
                    binding.layoutLoading.visibility = View.VISIBLE
                    binding.tvLoadingMessage.text = state.message
                }
                is CourseUiState.Success -> {
                    binding.layoutLoading.visibility = View.GONE
                    binding.tvAiSummary.text = state.data.summary
                    adapter.submitList(state.data.steps)
                    currentPlaces = state.data.steps.map { it.place }
                    drawItineraryOnMap(currentPlaces)
                }
                is CourseUiState.Error -> {
                    binding.layoutLoading.visibility = View.GONE
                    Toast.makeText(this, state.errorMsg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun loadNearbyPlacesAndGenerateCourse() {
        if (hasLocationPermission()) {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                val lat = location?.latitude ?: 37.5796
                val lng = location?.longitude ?: 126.9770
                fetchPlacesAndTriggerAI(lat, lng)
            }.addOnFailureListener {
                fetchPlacesAndTriggerAI(37.5796, 126.9770)
            }
        } else {
            fetchPlacesAndTriggerAI(37.5796, 126.9770)
        }
    }

    private fun fetchPlacesAndTriggerAI(lat: Double, lng: Double) {
        // Run network call on background thread, then launch Gemini course generation
        lifecycleScope.launch {
            binding.layoutLoading.visibility = View.VISIBLE
            binding.tvLoadingMessage.text = "주변 관광 정보를 불러오는 중..."
            val places = withContext(Dispatchers.IO) {
                repository.getNearbyPlaces(lat, lng)
            }
            viewModel.generateCourse(places, selectedKeywords)
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        googleMap?.uiSettings?.apply {
            isZoomControlsEnabled = true
            isScrollGesturesEnabled = false // Prevent scrolling collision inside nested scroll views
            isRotateGesturesEnabled = false
            isTiltGesturesEnabled = false
        }
        
        // If course is already loaded, draw it
        if (currentPlaces.isNotEmpty()) {
            drawItineraryOnMap(currentPlaces)
        }
    }

    private fun drawItineraryOnMap(places: List<TourPlace>) {
        val map = googleMap ?: return
        map.clear()

        if (places.isEmpty()) return

        val boundsBuilder = LatLngBounds.Builder()
        val polylineOptions = PolylineOptions()
            .width(8f)
            .color(Color.parseColor("#00D4FF")) // Neon Cyan color line connecting dots
            .jointType(JointType.ROUND)

        places.forEachIndexed { index, place ->
            val latLng = LatLng(place.latitude, place.longitude)
            boundsBuilder.include(latLng)
            polylineOptions.add(latLng)

            // Draw numbered marker
            map.addMarker(
                MarkerOptions()
                    .position(latLng)
                    .title(place.title)
                    .icon(createNumberedMarkerIcon(index + 1))
            )
        }

        // Add polyline line
        map.addPolyline(polylineOptions)

        // Focus camera to fit all waypoints
        val bounds = boundsBuilder.build()
        map.setOnMapLoadedCallback {
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100))
        }
    }

    private fun createNumberedMarkerIcon(number: Int): BitmapDescriptor {
        val size = 80
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00D4FF")
            style = Paint.Style.FILL
        }
        canvas.drawCircle((size / 2).toFloat(), (size / 2).toFloat(), (size / 2).toFloat(), paint)

        paint.color = Color.parseColor("#0A1628") // Dark navy inside
        canvas.drawCircle((size / 2).toFloat(), (size / 2).toFloat(), (size / 2 - 5).toFloat(), paint)

        paint.apply {
            color = Color.parseColor("#00D4FF") // Neon Cyan text
            textSize = 34f
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = 2f
            textAlign = Paint.Align.CENTER
        }
        val textHeight = paint.descent() - paint.ascent()
        val textOffset = textHeight / 2 - paint.descent()
        canvas.drawText(number.toString(), (size / 2).toFloat(), (size / 2).toFloat() + textOffset, paint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    private fun showPlaceDetail(place: TourPlace) {
        val bottomSheet = PlaceDetailBottomSheet.newInstance(place)
        bottomSheet.show(supportFragmentManager, "PlaceDetail")
    }
}

// Route adapter
class RouteStepsAdapter(private val onItemClick: (CourseStep) -> Unit) :
    RecyclerView.Adapter<RouteStepsAdapter.ViewHolder>() {

    private var items = listOf<CourseStep>()

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<CourseStep>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemRouteStepBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], position == items.size - 1)
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(private val binding: ItemRouteStepBinding) :
        RecyclerView.ViewHolder(binding.root) {

        @SuppressLint("SetTextI18n")
        fun bind(step: CourseStep, isLast: Boolean) {
            val place = step.place
            binding.tvStepNumber.text = (adapterPosition + 1).toString()
            binding.tvStepName.text = place.title
            binding.tvStepCategory.text = place.categoryName
            binding.tvStepDescription.text = step.instruction

            if (isLast || step.transitText.isEmpty()) {
                binding.layoutTransitInfo.visibility = View.GONE
                binding.viewTimelineLine.visibility = View.GONE
            } else {
                binding.layoutTransitInfo.visibility = View.VISIBLE
                binding.viewTimelineLine.visibility = View.VISIBLE
                binding.tvTransitText.text = step.transitText
            }

            if (!place.imageUrl.isNullOrEmpty()) {
                Glide.with(binding.root.context)
                    .load(place.imageUrl)
                    .centerCrop()
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery)
                    .into(binding.ivStepPlace)
            } else {
                binding.ivStepPlace.setImageResource(android.R.drawable.ic_menu_gallery)
            }

            binding.cvStepCard.setOnClickListener {
                onItemClick(step)
            }
        }
    }
}
