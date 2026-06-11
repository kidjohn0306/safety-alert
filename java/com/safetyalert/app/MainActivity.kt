package com.safetyalert.app

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.NavigationUI
import com.google.firebase.FirebaseApp
import com.safetyalert.app.databinding.ActivityMainBinding
import com.safetyalert.app.ui.main.MapFragment
import com.safetyalert.app.notification.NotificationScheduler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    @Inject lateinit var notificationScheduler: NotificationScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            android.util.Log.e("MainActivity", "onCreate 시작")
            FirebaseApp.initializeApp(this)
            android.util.Log.e("MainActivity", "Firebase 초기화 완료")

            binding = ActivityMainBinding.inflate(layoutInflater)
            setContentView(binding.root)
            android.util.Log.e("MainActivity", "레이아웃 설정 완료")

            setupNavigation()
            android.util.Log.e("MainActivity", "네비게이션 설정 완료")
            
            startNotificationService()
            android.util.Log.e("MainActivity", "알림 서비스 시작 완료")
            
            // 알림에서 클릭한 Intent 처리
            handleNotificationIntent(intent)
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "onCreate 크래시", e)
            android.widget.Toast.makeText(this, "앱 초기화 오류: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            e.printStackTrace()
        }
    }
    
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        handleNotificationIntent(intent)
    }
    
    /**
     * 알림 클릭 시 Intent 처리
     */
    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        
        try {
            // 교통사고 다발지역 알림 처리
            if (intent.getBooleanExtra("show_traffic_accident", false)) {
                val zoneLat = intent.getDoubleExtra("zone_latitude", 0.0)
                val zoneLng = intent.getDoubleExtra("zone_longitude", 0.0)
                
                if (zoneLat != 0.0 && zoneLng != 0.0) {
                    navigateToMapWithTrafficAccidentZone(zoneLat, zoneLng)
                }
                return
            }
            
            // 일반 사건 알림 처리
            val tab = intent.getStringExtra("tab")
            if (tab == "map") {
                binding.bottomNavigation.selectedItemId = R.id.nav_map
                
                // 지도 화면이 로드된 후 Intent 처리
                val navHostFragment = supportFragmentManager
                    .findFragmentById(R.id.nav_host_fragment_activity_main) as? NavHostFragment
                val mapFragment = navHostFragment?.childFragmentManager?.fragments?.find { it is MapFragment } as? MapFragment
                
                if (mapFragment != null) {
                    mapFragment.handleNotificationIntent(intent)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "알림 Intent 처리 실패", e)
        }
    }
    
    /**
     * 교통사고 다발지역으로 이동
     */
    fun navigateToMapWithTrafficAccidentZone(latitude: Double, longitude: Double) {
        // 하단 네비게이션에서 지도 탭 선택
        binding.bottomNavigation.selectedItemId = R.id.nav_map
        
        // MapFragment를 찾아서 교통사고 카테고리 선택 및 카메라 이동
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_activity_main) as? NavHostFragment
        val mapFragment = navHostFragment?.childFragmentManager?.fragments?.find { it is MapFragment } as? MapFragment
        
        if (mapFragment != null) {
            // 교통사고 카테고리 선택
            mapFragment.selectTrafficAccidentCategory()
            
            // 카메라 이동
            if (mapFragment.googleMap != null) {
                val location = com.google.android.gms.maps.model.LatLng(latitude, longitude)
                mapFragment.googleMap?.animateCamera(
                    com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(location, 16f)
                )
            }
        } else {
            // MapFragment가 아직 준비되지 않았으면 Intent 전달
            val args = Bundle().apply {
                putDouble("zone_latitude", latitude)
                putDouble("zone_longitude", longitude)
                putBoolean("show_traffic_accident", true)
            }
            navController.navigate(R.id.nav_map, args)
        }
    }

    private fun setupNavigation() {
        try {
            android.util.Log.e("MainActivity", "setupNavigation 시작")
            val navHostFragment = supportFragmentManager
                .findFragmentById(R.id.nav_host_fragment_activity_main) as? NavHostFragment
            if (navHostFragment == null) {
                android.util.Log.e("MainActivity", "NavHostFragment를 찾을 수 없음!")
                return
            }
            navController = navHostFragment.navController
            android.util.Log.e("MainActivity", "NavController 획득 완료")

        // --- [핵심 수정] ---
        // setupWithNavController를 호출하지 않고, 리스너를 직접 구현하여 모든 케이스를 제어합니다.

        binding.bottomNavigation.setOnItemSelectedListener { item ->
            // 1. 이미 선택된 탭을 다시 눌렀는지 확인 (신고 탭 제외)
            if (item.itemId != R.id.nav_report && item.itemId == binding.bottomNavigation.selectedItemId) {
                // '저장', '알림', '통계', 'MY' 탭을 다시 누른 경우
                // 해당 탭의 맨 처음 화면으로 돌아가도록 스택을 pop
                navController.popBackStack(item.itemId, false)
                return@setOnItemSelectedListener true
            }

            // 2. '신고' 탭을 특별하게 처리하는 로직 (기존 코드 유지)
            if (item.itemId == R.id.nav_report) {
                // 신고 화면은 별도의 Fragment로 이동하지 않고, 지도 위에서 BottomSheet/다이얼로그만 표시합니다.
                showReportDialog()
                return@setOnItemSelectedListener true
            }

            // 3. 그 외의 새로운 탭을 선택한 경우, 기본 네비게이션 동작을 수행
            NavigationUI.onNavDestinationSelected(item, navController)
            true
        }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "setupNavigation 오류", e)
            android.widget.Toast.makeText(this, "네비게이션 설정 오류: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun showReportDialog() {
        // 현재 화면에 떠 있는 프래그먼트를 찾음 (기존 코드 유지)
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_activity_main) as NavHostFragment // ID 확인
        val currentFragment = navHostFragment.childFragmentManager.fragments.getOrNull(0)

        // 현재 프래그먼트가 MapFragment인 경우에만 다이얼로그 호출
        if (currentFragment is MapFragment) {
            currentFragment.showAddIncidentDialog()
        }
    }

    private fun startNotificationService() {
        try {
            // 개선된 알림 서비스 시작 (15분마다 체크)
            notificationScheduler.startEnhancedIncidentNotifications()
            android.util.Log.e("MainActivity", "알림 서비스 시작 성공")
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "알림 서비스 시작 실패", e)
            // 알림 서비스 실패는 치명적이지 않으므로 계속 진행
        }
    }

    fun navigateToMapWithIncident(latitude: Float, longitude: Float, incidentId: String, type: String, title: String) {
        // 하단 네비게이션에서 지도 탭 선택
        binding.bottomNavigation.selectedItemId = R.id.nav_map
        
        // MapFragment를 찾아서 args 전달
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_activity_main) as? NavHostFragment
        val mapFragment = navHostFragment?.childFragmentManager?.fragments?.find { it is MapFragment } as? MapFragment
        
        if (mapFragment != null && mapFragment.googleMap != null) {
            // MapFragment가 이미 준비되어 있으면 카메라 이동
            val location = com.google.android.gms.maps.model.LatLng(latitude.toDouble(), longitude.toDouble())
            mapFragment.googleMap?.animateCamera(
                com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(location, 16f)
            )
            // 사건 상세 정보 표시
            val incident = com.safetyalert.app.data.Incident(
                id = incidentId,
                type = type,
                title = title,
                latitude = latitude.toDouble(),
                longitude = longitude.toDouble()
            )
            mapFragment.showIncidentDetailForNavigation(incident)
        } else {
            // MapFragment가 아직 준비되지 않았으면 args로 navigate
            val args = Bundle().apply {
                putFloat("latitude", latitude)
                putFloat("longitude", longitude)
                putString("incidentId", incidentId)
                putString("type", type)
                putString("title", title)
            }
            navController.navigate(R.id.nav_map, args)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // 앱 종료 시 알림 서비스 중지 (선택사항)
        // notificationScheduler.stopIncidentNotifications()
    }
}
