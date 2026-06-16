import { useState, useEffect } from 'react'
import { equipmentTypeDictApi, EquipmentTypeOption } from '@/services/equipmentApi'

const FALLBACK_OPTIONS: EquipmentTypeOption[] = [
  { value: 'pump', label: '泵类设备' },
  { value: 'compressor', label: '压缩机' },
  { value: 'motor', label: '电机' },
  { value: 'gearbox', label: '减速机' },
  { value: 'cnc', label: '数控机床' },
  { value: 'conveyor', label: '输送设备' },
  { value: 'robot', label: '机器人/机械臂' },
  { value: 'welder', label: '焊接设备' },
  { value: 'DEFAULT', label: '通用设备' },
]

export function useEquipmentTypeOptions() {
  const [options, setOptions] = useState<EquipmentTypeOption[]>(FALLBACK_OPTIONS)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let cancelled = false
    equipmentTypeDictApi.listOptions()
      .then((data) => {
        if (!cancelled && Array.isArray(data) && data.length > 0) {
          setOptions(data)
        }
      })
      .catch(() => {
        // 保留 fallback 选项，UI 仍可用
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })
    return () => { cancelled = true }
  }, [])

  const labelMap = Object.fromEntries(options.map(o => [o.value, o.label]))

  const equipmentTypeLabel = (code: string) => labelMap[code] || code

  return { options, loading, equipmentTypeLabel }
}
