export type Theme = 'system' | 'light' | 'dark'

const KEY = 'theme'
const systemDark = window.matchMedia('(prefers-color-scheme: dark)')

export function storedTheme(): Theme {
  const value = localStorage.getItem(KEY)
  return value === 'light' || value === 'dark' ? value : 'system'
}

function apply() {
  const theme = storedTheme()
  const dark = theme === 'dark' || (theme === 'system' && systemDark.matches)
  document.documentElement.dataset.theme = dark ? 'dark' : 'light'
}

export function chooseTheme(theme: Theme) {
  localStorage.setItem(KEY, theme)
  apply()
}

apply()
systemDark.addEventListener('change', apply)
