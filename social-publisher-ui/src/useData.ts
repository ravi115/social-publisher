import { useCallback, useEffect, useState } from 'react'
import { ApiError } from './api'

/** Loads data, reloads on demand, and signs out when the key stops working. */
export function useData<T>(load: () => Promise<T>, onUnauthorized: () => void) {
  const [data, setData] = useState<T>()
  const [error, setError] = useState('')

  const fail = useCallback(
    (e: unknown) => {
      if (e instanceof ApiError && e.status === 401) onUnauthorized()
      else setError((e as Error).message)
    },
    [onUnauthorized],
  )

  const reload = useCallback(() => load().then(setData).catch(fail), [load, fail])

  useEffect(() => {
    void reload()
  }, [reload])

  /** Runs a change, then reloads. */
  const run = useCallback(
    async (change: () => Promise<unknown>) => {
      setError('')
      try {
        await change()
        await reload()
        return true
      } catch (e) {
        fail(e)
        return false
      }
    },
    [reload, fail],
  )

  return { data, error, run }
}
