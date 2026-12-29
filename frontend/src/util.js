function parse(iso) {
  // Java sends nanoseconds (.075969100Z). Some browsers only like milliseconds, so cut the extra digits.
  return new Date(iso.replace(/(\.\d{3})\d+/, '$1'))
}

export function timeAgo(iso) {
  if (!iso) return '-'
  const seconds = Math.max(0, Math.round((Date.now() - parse(iso).getTime()) / 1000))
  if (seconds < 5) return 'just now'
  if (seconds < 60) return seconds + ' s ago'
  const minutes = Math.round(seconds / 60)
  if (minutes < 60) return minutes + ' min ago'
  const hours = Math.round(minutes / 60)
  if (hours < 48) return hours + ' h ago'
  return Math.round(hours / 24) + ' d ago'
}

export function clock(iso) {
  return iso ? parse(iso).toLocaleTimeString() : '-'
}

export function label(text) {
  return text ? text.replace(/_/g, ' ') : '' //all occurences of an underscore are replaced with a space
}