package com.safetyalert.app.data.model

import java.io.Serializable

data class EmergencyHospital(
    val hpid: String,            // 기관 ID
    val dutyName: String,        // 기관명
    val dutyTel3: String?,       // 응급실전화 (핵심 정보)
    val dutyAddr: String?,       // 주소
    val hvcc: Int?,              // 신경중환자실
    val hvncc: Int?,             // 신생중환자실
    val hvccc: Int?,             // 흉부중환자실
    val hvicc: Int?,             // 일반중환자실
    val hvec: Int?,              // 응급실 병상 수 (핵심 정보)
    val hvoc: Int?,              // 수술실
    val hvgc: Int?,              // 입원실
    // 진단 장비 가용 여부 (핵심 정보)
    val hvctayn: String?,        // CT가용(가/부) - "Y" 또는 "N"
    val hvmriayn: String?,       // MRI가용(가/부) - "Y" 또는 "N"
    val hvangioayn: String?,     // 조영촬영기가용(가/부) - "Y" 또는 "N"
    val hvventiayn: String?,      // 인공호흡기가용(가/부) - "Y" 또는 "N"
    val hvamyn: String?,          // 구급차가용여부 - "Y" 또는 "N"
    val latitude: Double?,
    val longitude: Double?
) : Serializable {
    /**
     * CT 사용 가능 여부
     */
    fun hasCT(): Boolean = hvctayn == "Y"
    
    /**
     * MRI 사용 가능 여부
     */
    fun hasMRI(): Boolean = hvmriayn == "Y"
    
    /**
     * 조영촬영기 사용 가능 여부
     */
    fun hasAngio(): Boolean = hvangioayn == "Y"
    
    /**
     * 인공호흡기 사용 가능 여부
     */
    fun hasVentilator(): Boolean = hvventiayn == "Y"
    
    /**
     * 구급차 사용 가능 여부
     */
    fun hasAmbulance(): Boolean = hvamyn == "Y"
    
    /**
     * 응급실 병상 사용 가능 여부 (병상이 있는지)
     */
    fun hasEmergencyBed(): Boolean = hvec != null && hvec > 0
}

