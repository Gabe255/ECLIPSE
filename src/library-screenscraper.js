const API_ROOT = 'https://api.screenscraper.fr/api2/';
const SOFT_NAME = 'ECLIPSE';
const REGION_ORDER = ['us', 'wor', 'eu', 'fr', 'jp', 'ss'];
const pause = ms => new Promise(resolve => setTimeout(resolve, ms));

const normalize = value => String(value || '').normalize('NFKD')
  .replace(/[\u0300-\u036f]/g, '').toLowerCase()
  .replace(/\([^)]*\)|\[[^\]]*\]/g, ' ')
  .replace(/[^a-z0-9]+/g, ' ').trim().replace(/\s+/g, ' ');

function buildParams(credentials, extra = {}) {
  const params = new URLSearchParams({
    devid: credentials.devId,
    devpassword: credentials.devPassword,
    softname: SOFT_NAME,
    output: 'json',
    ...extra
  });
  if (credentials.username) params.set('ssid', credentials.username);
  if (credentials.password) params.set('sspassword', credentials.password);
  return params;
}

async function request(endpoint, credentials, extra = {}) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 18000);
  try {
    const response = await fetch(API_ROOT + endpoint + '?' + buildParams(credentials, extra), {
      headers: { Accept: 'application/json' },
      signal: controller.signal
    });
    if (response.status === 403) throw new Error('ScreenScraper rejected the developer credentials. Check the developer ID and password.');
    if (response.status === 404) return null;
    if (response.status === 429 || response.status === 430 || response.status === 431) {
      const error = new Error('ScreenScraper quota or request limit reached. The scan has paused safely.');
      error.pause = true;
      throw error;
    }
    if (response.status === 426) throw new Error('ScreenScraper requires an updated/authorized software client.');
    if (!response.ok) throw new Error('ScreenScraper request failed (' + response.status + ').');
    const payload = await response.json();
    if (payload?.response?.serveurs?.erreur || payload?.response?.erreur) {
      throw new Error(String(payload.response.serveurs.erreur || payload.response.erreur));
    }
    return payload?.response ?? payload;
  } catch (error) {
    if (error?.name === 'AbortError') throw new Error('ScreenScraper request timed out.');
    if (error instanceof TypeError) throw new Error('ScreenScraper could not be reached. Check the connection; the Android WebView may also be blocking this provider request.');
    throw error;
  } finally {
    clearTimeout(timeout);
  }
}

function asArray(value) {
  if (Array.isArray(value)) return value;
  if (!value || typeof value !== 'object') return [];
  if (Array.isArray(value.jeu)) return value.jeu;
  if (value.jeu && typeof value.jeu === 'object') return [value.jeu];
  return [value];
}

function getGames(payload) {
  return asArray(payload?.jeux ?? payload?.jeu ?? payload?.response?.jeux ?? payload?.response?.jeu)
    .filter(item => item && typeof item === 'object');
}

function gameNames(item) {
  const names = item.noms && typeof item.noms === 'object' ? item.noms : {};
  return [
    names.nom_us, names.nom_eu, names.nom_wor, names.nom_fr,
    names.nom_ss, item.nom
  ].filter(value => typeof value === 'string' && value.trim());
}

function firstSecureUrl(value) {
  if (typeof value !== 'string') return '';
  try {
    const url = new URL(value);
    return url.protocol === 'https:' ? url.href : '';
  } catch { return ''; }
}

function findUrlByKey(value, pattern) {
  if (!value || typeof value !== 'object') return '';
  for (const [key, child] of Object.entries(value)) {
    if (pattern.test(key)) {
      const direct = firstSecureUrl(child);
      if (direct) return direct;
      if (child && typeof child === 'object') {
        const nested = findUrlByKey(child, /media|url/i);
        if (nested) return nested;
      }
    }
  }
  for (const child of Object.values(value)) {
    if (child && typeof child === 'object') {
      const nested = findUrlByKey(child, pattern);
      if (nested) return nested;
    }
  }
  return '';
}

function regionValue(value) {
  if (!value || typeof value !== 'object') return '';
  for (const region of REGION_ORDER) {
    const candidate = value['media_boitier_2d_' + region] ||
      value['media_wheel_' + region] || value['media_flyer_' + region];
    const url = firstSecureUrl(candidate);
    if (url) return url;
  }
  return findUrlByKey(value, /media_boitier_2d_|media_wheel_|media_flyer_/i);
}

function mapGame(item, game) {
  const names = gameNames(item);
  const title = names.find(name => normalize(name) === normalize(game.title)) || names[0] || item.nom || game.title;
  const media = item.medias || {};
  const synopsis = item.synopsis || {};
  const description = synopsis.synopsis_en || synopsis.synopsis_us || synopsis.synopsis_wor ||
    Object.values(synopsis).find(value => typeof value === 'string') || '';
  const dates = item.dates || {};
  const released = dates.date_us || dates.date_eu || dates.date_wor || dates.date_fr ||
    Object.values(dates).find(value => typeof value === 'string') || '';
  const box = regionValue(media.media_boitiers?.media_boitiers_2d || media);
  const hero = firstSecureUrl(media.media_fanart);
  const screenshot = firstSecureUrl(media.media_screenshot);
  const logo = firstSecureUrl(media.media_marquee) ||
    regionValue(media.media_wheels || {});
  const genres = item.genres?.genres_en || item.genres?.genres_us || item.genres?.genres_wor || [];
  const genreNames = Array.isArray(genres)
    ? genres.map(value => typeof value === 'string' ? value : value?.genre_en || value?.nom).filter(Boolean)
    : [];
  return {
    title,
    metadata: {
      provider: 'ScreenScraper',
      providerId: String(item.id || ''),
      system: item.systeme?.nom || '',
      developer: item.developpeur || '',
      publisher: item.editeur || '',
      description: String(description || ''),
      released: String(released || ''),
      genres: genreNames,
      rating: item.note ?? null,
      fetchedAt: new Date().toISOString()
    },
    artwork: {
      ...(box ? { grid: box } : {}),
      ...(hero ? { hero } : {}),
      ...(screenshot ? { screenshot } : {}),
      ...(logo ? { logo } : {}),
      source: 'ScreenScraper',
      gameId: String(item.id || '')
    }
  };
}

export async function enrichLibraryScreenScraper({ games, credentials, save, onProgress = () => {}, limit = 8 }) {
  if (!Array.isArray(games) || typeof save !== 'function') throw new Error('The game library could not be prepared for ScreenScraper.');
  if (!credentials?.devId?.trim() || !credentials?.devPassword?.trim()) {
    throw new Error('Add your ScreenScraper developer ID and developer password before scraping.');
  }
  const pending = games.filter(game => game && typeof game.title === 'string' && game.title.trim())
    .filter(game => !game.metadata?.providerId || game.metadata?.provider === 'RAWG')
    .slice(0, Math.max(1, Math.min(8, Number(limit) || 8)));
  const result = { total: pending.length, processed: 0, updated: 0, skipped: 0, failed: 0, paused: false, errors: [] };
  for (const game of pending) {
    onProgress({ ...result, currentTitle: game.title });
    try {
      const payload = await request('jeuRecherche.php', credentials, { recherche: game.title });
      const matches = getGames(payload);
      const target = normalize(game.title);
      const match = matches.find(item => gameNames(item).some(name => normalize(name) === target));
      if (!match) {
        result.skipped++;
        result.errors.push({ title: game.title, reason: 'No exact ScreenScraper title match; left unchanged.' });
      } else {
        const mapped = mapGame(match, game);
        const previous = { metadata: game.metadata, artwork: game.artwork, year: game.year, tag: game.tag };
        game.metadata = mapped.metadata;
        game.artwork = { ...(game.artwork || {}), ...Object.fromEntries(Object.entries(mapped.artwork).filter(([key, value]) => key === 'source' || key === 'gameId' || !game.artwork?.[key] ? [key, value] : false)) };
        if (!game.year && mapped.metadata.released) game.year = mapped.metadata.released.slice(0, 4);
        if (!game.tag && mapped.metadata.genres?.length) game.tag = mapped.metadata.genres[0];
        try {
          save();
          result.updated++;
        } catch (error) {
          Object.assign(game, previous);
          throw new Error('Could not save ScreenScraper results. Check available device storage.');
        }
      }
    } catch (error) {
      result.failed++;
      result.errors.push({ title: game.title, reason: error?.message || 'ScreenScraper lookup failed.' });
      if (error?.pause) { result.paused = true; break; }
    }
    result.processed++;
    onProgress({ ...result, currentTitle: game.title });
    await pause(1100);
  }
  onProgress({ ...result, processed: Math.min(result.processed, result.total), currentTitle: '' });
  return result;
}
