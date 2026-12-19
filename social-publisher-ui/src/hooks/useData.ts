import { useCallback, useEffect, useRef, useState } from 'react'
import { ApiError } from '../api'

/** Turns any failure into text; a 401 means the key stopped working, so it signs out. */
export function useFailure(onUnauthorized: () => void) {
  const [error, setError] = useState('')
  const fail = useCallback(
    (e: unknown) => {
      if (e instanceof ApiError && e.status === 401) onUnauthorized()
      else setError((e as Error).message)
    },
    [onUnauthorized],
  )
  return { error, setError, fail }
}

/** Loads data, reloads on demand, and signs out when the key stops working. */
export function useData<T>(load: () => Promise<T>, onUnauthorized: () => void) {
  const [data, setData] = useState<T>()
  const { error, setError, fail } = useFailure(onUnauthorized)

  const reload = useCallback(
    () =>
      load()
        .then((value) => {
          setData(value)
          setError('')
        })
        .catch(fail),
    [load, fail, setError],
  )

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
    [reload, fail, setError],
  )

  return { data, error, run, reload }
}

/** Calls `tick` every `ms` while `ms` is a number and the tab is visible. */
export function usePolling(tick: () => void, ms: number | null) {
  const latest = useRef(tick)
  useEffect(() => {
    latest.current = tick
  })
  useEffect(() => {
    if (ms === null) return
    const timer = window.setInterval(() => {
      if (!document.hidden) latest.current()
    }, ms)
    return () => window.clearInterval(timer)
  }, [ms])
}
