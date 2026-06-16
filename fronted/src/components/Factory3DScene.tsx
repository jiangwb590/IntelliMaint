import React, { useRef, useMemo, useState } from 'react'
import { Canvas, useFrame, useThree } from '@react-three/fiber'
import { OrbitControls, Html, Text, ContactShadows } from '@react-three/drei'
import * as THREE from 'three'
import type { EquipmentMarkerDTO, WorkshopOverviewDTO, FloorSummaryDTO } from '../services/factoryMapApi'

// ==================== 类型 ====================

export type ViewLevel = 'factory' | 'workshop' | 'floor'

export interface Factory3DSceneProps {
  viewLevel: ViewLevel
  workshops: WorkshopOverviewDTO[]
  selectedWorkshop: WorkshopOverviewDTO | null
  selectedFloor: FloorSummaryDTO | null
  markers: EquipmentMarkerDTO[]
  onWorkshopClick?: (workshop: WorkshopOverviewDTO) => void
  onFloorClick?: (floor: FloorSummaryDTO) => void
  onMarkerClick?: (marker: EquipmentMarkerDTO) => void
  selectedId?: string | null
}

// ==================== 颜色工具 ====================

const healthColor = (score: number | null): string => {
  if (score == null) return '#6b7280'
  if (score >= 85) return '#10b981'
  if (score >= 70) return '#f59e0b'
  return '#ef4444'
}

const workshopColor = (index: number): string => {
  const colors = ['#6366f1', '#3b82f6', '#8b5cf6', '#06b6d4', '#0ea5e9', '#a855f7']
  return colors[index % colors.length]
}

// ==================== 设备标记3D ====================

const markerTypeGeometry = (type: string): string => {
  switch (type) {
    case 'CNC': return 'box'
    case 'MACHINE': return 'cylinder'
    case 'PUMP': return 'sphere'
    case 'ROBOT': return 'cone'
    case 'CONVEYOR': return 'box'
    default: return 'box'
  }
}

function EquipmentMarker3D({ marker, onClick, isSelected }: {
  marker: EquipmentMarkerDTO
  onClick?: () => void
  isSelected: boolean
}) {
  const meshRef = useRef<THREE.Mesh>(null)
  const [hovered, setHovered] = useState(false)
  const [showTooltip, setShowTooltip] = useState(false)

  const x = (marker.positionX / 100) * 20 - 10
  const z = (marker.positionY / 100) * 14 - 7
  const color = healthColor(marker.healthScore)

  useFrame((state) => {
    if (meshRef.current && marker.hasActiveAlert) {
      const t = state.clock.elapsedTime
      const scale = 1 + Math.sin(t * 3) * 0.05
      meshRef.current.scale.setScalar(scale)
    }
  })

  const geometry = markerTypeGeometry(marker.markerType)
  const size = (marker.markerSize || 1) * 0.4

  return (
    <group position={[x, 0.5, z]}>
      <mesh
        ref={meshRef}
        onClick={(e) => { e.stopPropagation(); onClick?.() }}
        onPointerOver={(e) => { e.stopPropagation(); setHovered(true); setShowTooltip(true) }}
        onPointerOut={() => { setHovered(false); setShowTooltip(false) }}
      >
        {geometry === 'cylinder' && <cylinderGeometry args={[size * 0.4, size * 0.4, size, 16]} />}
        {geometry === 'sphere' && <sphereGeometry args={[size * 0.4, 16, 16]} />}
        {geometry === 'cone' && <coneGeometry args={[size * 0.3, size, 16]} />}
        {geometry === 'box' && <boxGeometry args={[size * 0.6, size * 0.6, size * 0.6]} />}
        <meshStandardMaterial
          color={isSelected ? '#6366f1' : hovered ? '#818cf8' : color}
          emissive={marker.hasActiveAlert ? '#ef4444' : isSelected ? '#6366f1' : color}
          emissiveIntensity={marker.hasActiveAlert ? 0.5 : hovered ? 0.3 : 0.1}
          metalness={0.3}
          roughness={0.6}
        />
      </mesh>
      <mesh position={[0, -0.25, 0]} rotation={[-Math.PI / 2, 0, 0]}>
        <circleGeometry args={[size * 0.5, 32]} />
        <meshStandardMaterial color={color} transparent opacity={0.3} />
      </mesh>
      {showTooltip && (
        <Html position={[0, 1.2, 0]} center distanceFactor={10}>
          <div style={{
            background: 'rgba(15, 17, 23, 0.92)',
            backdropFilter: 'blur(8px)',
            border: '1px solid rgba(99, 102, 241, 0.3)',
            borderRadius: 8,
            padding: '8px 12px',
            color: '#fff',
            fontSize: 12,
            whiteSpace: 'nowrap',
            pointerEvents: 'none',
            boxShadow: '0 4px 12px rgba(0,0,0,0.3)',
          }}>
            <div style={{ fontWeight: 600, marginBottom: 2 }}>{marker.equipmentName}</div>
            <div style={{ color: '#a5b4fc', fontSize: 11 }}>{marker.equipmentCode}</div>
            {marker.healthScore != null && (
              <div style={{ color, fontWeight: 500, marginTop: 2 }}>健康度: {marker.healthScore}%</div>
            )}
            {marker.zoneLabel && (
              <div style={{ color: '#94a3b8', fontSize: 11 }}>{marker.zoneLabel}</div>
            )}
          </div>
        </Html>
      )}
    </group>
  )
}

// ==================== 车间3D块 (工厂总览层) ====================

function WorkshopBlock3D({ workshop, index, onClick }: {
  workshop: WorkshopOverviewDTO
  index: number
  onClick?: () => void
}) {
  const meshRef = useRef<THREE.Mesh>(null)
  const [hovered, setHovered] = useState(false)
  const color = workshopColor(index)

  // 2x2 网格布局
  const col = index % 2
  const row = Math.floor(index / 2)
  const x = col * 10 - 5
  const z = row * 8 - 4

  useFrame((state) => {
    if (meshRef.current && hovered) {
      const t = state.clock.elapsedTime
      meshRef.current.position.y = 1.2 + Math.sin(t * 2) * 0.05
    }
  })

  return (
    <group position={[x, 0, z]}>
      <mesh
        ref={meshRef}
        position={[0, 1.2, 0]}
        onClick={(e) => { e.stopPropagation(); onClick?.() }}
        onPointerOver={(e) => { e.stopPropagation(); setHovered(true); document.body.style.cursor = 'pointer' }}
        onPointerOut={() => { setHovered(false); document.body.style.cursor = 'default' }}
      >
        <boxGeometry args={[8, 1.8, 6]} />
        <meshStandardMaterial
          color={hovered ? color : '#1e293b'}
          emissive={color}
          emissiveIntensity={hovered ? 0.4 : 0.15}
          metalness={0.2}
          roughness={0.7}
          transparent
          opacity={0.85}
        />
      </mesh>
      {/* 边框 */}
      <lineSegments position={[0, 1.2, 0]}>
        <edgesGeometry args={[new THREE.BoxGeometry(8, 1.8, 6)]} />
        <lineBasicMaterial color={color} transparent opacity={hovered ? 0.8 : 0.4} />
      </lineSegments>
      {/* 车间名称 */}
      <Text
        position={[0, 2.5, 0]}
        fontSize={0.45}
        color="#f1f5f9"
        anchorX="center"
        anchorY="middle"
        fontWeight="bold"
      >
        {workshop.name}
      </Text>
      {/* 统计信息 */}
      <Text
        position={[0, 1.8, 0]}
        fontSize={0.28}
        color="#94a3b8"
        anchorX="center"
        anchorY="middle"
      >
        {`设备: ${workshop.totalEquipment} | 层数: ${workshop.floorCount}`}
      </Text>
      {/* 健康度条 */}
      {workshop.floors.length > 0 && (
        <group position={[0, 0.6, 3.1]}>
          {workshop.floors.map((floor, fi) => {
            const total = floor.equipmentCount || 1
            const healthyPct = floor.healthyCount / total
            const warningPct = floor.warningCount / total
            return (
              <group key={floor.id} position={[0, -fi * 0.35, 0]}>
                <mesh position={[-2, 0, 0]}>
                  <planeGeometry args={[4, 0.2]} />
                  <meshBasicMaterial color="#1e293b" />
                </mesh>
                <mesh position={[-2 + healthyPct * 2, 0, 0]}>
                  <planeGeometry args={[healthyPct * 4, 0.2]} />
                  <meshBasicMaterial color="#10b981" />
                </mesh>
                <Text position={[2.6, 0, 0]} fontSize={0.18} color="#94a3b8" anchorX="left">
                  {floor.name}
                </Text>
              </group>
            )
          })}
        </group>
      )}
    </group>
  )
}

// ==================== 产线/楼层3D块 (车间层) ====================

function FloorBlock3D({ floor, index, onClick }: {
  floor: FloorSummaryDTO
  index: number
  onClick?: () => void
}) {
  const [hovered, setHovered] = useState(false)
  const color = workshopColor(index)

  const col = index % 3
  const row = Math.floor(index / 3)
  const x = col * 7 - 7
  const z = row * 6 - 3

  const total = floor.equipmentCount || 1
  const healthyPct = Math.round((floor.healthyCount / total) * 100)

  return (
    <group position={[x, 0, z]}>
      <mesh
        position={[0, 0.8, 0]}
        onClick={(e) => { e.stopPropagation(); onClick?.() }}
        onPointerOver={(e) => { e.stopPropagation(); setHovered(true); document.body.style.cursor = 'pointer' }}
        onPointerOut={() => { setHovered(false); document.body.style.cursor = 'default' }}
      >
        <boxGeometry args={[5.5, 1.2, 4.5]} />
        <meshStandardMaterial
          color={hovered ? color : '#0f172a'}
          emissive={color}
          emissiveIntensity={hovered ? 0.4 : 0.12}
          metalness={0.2}
          roughness={0.7}
          transparent
          opacity={0.85}
        />
      </mesh>
      <lineSegments position={[0, 0.8, 0]}>
        <edgesGeometry args={[new THREE.BoxGeometry(5.5, 1.2, 4.5)]} />
        <lineBasicMaterial color={color} transparent opacity={hovered ? 0.8 : 0.3} />
      </lineSegments>
      <Text position={[0, 1.8, 0]} fontSize={0.38} color="#f1f5f9" anchorX="center" fontWeight="bold">
        {floor.name}
      </Text>
      <Text position={[0, 1.35, 0]} fontSize={0.24} color="#94a3b8" anchorX="center">
        {`设备: ${floor.equipmentCount} | 健康: ${healthyPct}%`}
      </Text>
      {/* 状态圆点 */}
      <group position={[0, 0.4, 2.35]}>
        {floor.healthyCount > 0 && (
          <mesh position={[-1, 0, 0]}>
            <sphereGeometry args={[0.12, 16, 16]} />
            <meshBasicMaterial color="#10b981" />
          </mesh>
        )}
        {floor.warningCount > 0 && (
          <mesh position={[0, 0, 0]}>
            <sphereGeometry args={[0.12, 16, 16]} />
            <meshBasicMaterial color="#f59e0b" />
          </mesh>
        )}
        {floor.criticalCount > 0 && (
          <mesh position={[1, 0, 0]}>
            <sphereGeometry args={[0.12, 16, 16]} />
            <meshBasicMaterial color="#ef4444" />
          </mesh>
        )}
      </group>
    </group>
  )
}

// ==================== 地面与灯光 ====================

function Ground() {
  return (
    <group>
      <mesh rotation={[-Math.PI / 2, 0, 0]} position={[0, -0.01, 0]} receiveShadow>
        <planeGeometry args={[30, 22]} />
        <meshStandardMaterial color="#1e293b" metalness={0.1} roughness={0.9} />
      </mesh>
      <gridHelper args={[30, 30, '#334155', '#1e293b']} position={[0, 0.01, 0]} />
      <ambientLight intensity={0.3} />
      <directionalLight position={[5, 10, 5]} intensity={0.8} castShadow />
      <pointLight position={[-5, 5, 0]} intensity={0.4} color="#6366f1" />
      <pointLight position={[5, 5, 0]} intensity={0.4} color="#6366f1" />
    </group>
  )
}

// ==================== 场景 - 工厂总览 ====================

function FactoryOverviewScene({ workshops, onWorkshopClick }: {
  workshops: WorkshopOverviewDTO[]
  onWorkshopClick?: (workshop: WorkshopOverviewDTO) => void
}) {
  return (
    <>
      <Ground />
      <Text
        position={[0, 5, -8]}
        fontSize={0.6}
        color="#6366f1"
        anchorX="center"
        fontWeight="bold"
      >
        工厂总览
      </Text>
      {workshops.map((ws, i) => (
        <WorkshopBlock3D
          key={ws.id}
          workshop={ws}
          index={i}
          onClick={() => onWorkshopClick?.(ws)}
        />
      ))}
      <OrbitControls makeDefault maxPolarAngle={Math.PI / 2.2} minDistance={8} maxDistance={30} target={[0, 1, 0]} />
      <ContactShadows position={[0, -0.01, 0]} opacity={0.4} scale={20} blur={2} />
    </>
  )
}

// ==================== 场景 - 车间详情 ====================

function WorkshopDetailScene({ workshop, onFloorClick }: {
  workshop: WorkshopOverviewDTO
  onFloorClick?: (floor: FloorSummaryDTO) => void
}) {
  return (
    <>
      <Ground />
      <Text
        position={[0, 5, -8]}
        fontSize={0.5}
        color="#6366f1"
        anchorX="center"
        fontWeight="bold"
      >
        {workshop.name}
      </Text>
      {workshop.floors.map((floor, i) => (
        <FloorBlock3D
          key={floor.id}
          floor={floor}
          index={i}
          onClick={() => onFloorClick?.(floor)}
        />
      ))}
      <OrbitControls makeDefault maxPolarAngle={Math.PI / 2.2} minDistance={5} maxDistance={25} target={[0, 1, 0]} />
      <ContactShadows position={[0, -0.01, 0]} opacity={0.4} scale={20} blur={2} />
    </>
  )
}

// ==================== 场景 - 产线/楼层设备 ====================

function FloorEquipmentScene({ markers, onMarkerClick, selectedId }: {
  markers: EquipmentMarkerDTO[]
  onMarkerClick?: (marker: EquipmentMarkerDTO) => void
  selectedId?: string | null
}) {
  return (
    <>
      <Ground />
      {markers.map((marker) => (
        <EquipmentMarker3D
          key={marker.positionId}
          marker={marker}
          isSelected={selectedId === marker.equipmentId}
          onClick={() => onMarkerClick?.(marker)}
        />
      ))}
      <OrbitControls makeDefault maxPolarAngle={Math.PI / 2.2} minDistance={5} maxDistance={30} target={[0, 0, 0]} />
      <ContactShadows position={[0, -0.01, 0]} opacity={0.4} scale={20} blur={2} />
    </>
  )
}

// ==================== 导出 ====================

export default function Factory3DScene({
  viewLevel,
  workshops,
  selectedWorkshop,
  selectedFloor,
  markers,
  onWorkshopClick,
  onFloorClick,
  onMarkerClick,
  selectedId,
}: Factory3DSceneProps) {
  return (
    <Canvas
      camera={{ position: [12, 10, 12], fov: 50 }}
      shadows
      style={{ background: '#0a0e1a' }}
      onPointerMissed={() => {}}
    >
      {viewLevel === 'factory' && (
        <FactoryOverviewScene workshops={workshops} onWorkshopClick={onWorkshopClick} />
      )}
      {viewLevel === 'workshop' && selectedWorkshop && (
        <WorkshopDetailScene workshop={selectedWorkshop} onFloorClick={onFloorClick} />
      )}
      {viewLevel === 'floor' && (
        <FloorEquipmentScene markers={markers} onMarkerClick={onMarkerClick} selectedId={selectedId} />
      )}
    </Canvas>
  )
}
