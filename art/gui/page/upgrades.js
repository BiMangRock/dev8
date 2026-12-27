// 상점과 업그레이드 내용. 가격, 한도, 조건은 dev6 master의 거래 코드와 같다.
const ROMAN = ['I', 'II', 'III', 'IV', 'V'];
const NAMES = {
  'v/cobblestone': '조약돌', 'v/gold_block': '금 블록', 'v/iron_block': '철 블록', 'v/amethyst_block': '자수정 블록', 'v/snow_block': '눈 블록', 'v/emerald_block': '에메랄드 블록', 'v/planks': '참나무 판자',
  'v/carved_pumpkin': '조각한 호박', 'v/iron': '철 주괴', 'v/gold': '금 주괴', 'v/diamond': '다이아몬드', 'v/emerald': '에메랄드', 'v/xp_bottle': '경험치 병', 'v/rotten_flesh': '썩은 고기', 'i/condensed_emerald': '응축된 에메랄드',
};
// 터렛 스폰알. cost 안의 묶음이 여러 개면 그중 하나를 골라서 낸다
const EGGS = [
  { id: 'villager_turret', egg: 'villager_turret', short: '주민', name: '주민 터렛', text: '활을 쏘는 사냥꾼. 업그레이드가 가장 다양해요.', cost: [[['v/cobblestone', 3]]] },
  { id: 'resource_villager', egg: 'resource_villager', short: '자원 수확', name: '자원 수확 주민', text: '자원을 캐면 웨이브가 시작돼요. 꼭 지켜 주세요.', cost: [[['v/cobblestone', 3]]] },
  { id: 'resource_villager_easy', egg: 'resource_villager_easy', short: '쉬운 자원', name: '자원 수확 (쉬움)', text: '약한 좀비만 와요. 자원도 조금 나와요.', cost: [[['v/cobblestone', 3]]] },
  { id: 'healer_turret', egg: 'healer_turret', short: '치유 토템', name: '치유 토템', text: '가장 많이 다친 아군부터 치유해요.', cost: [[['v/gold_block', 1]]] },
  { id: 'bee_summoner_turret', egg: 'bee_turret', short: '벌 소환사', name: '벌 소환사', text: '벌떼를 불러 좀비를 쏘게 해요.', cost: [[['v/gold_block', 1]]] },
  { id: 'trident_turret', egg: 'trident_turret', short: '삼지창', name: '삼지창 터렛', text: '느리지만 아주 센 한 방을 던져요.', cost: [[['v/diamond', 4]]] },
  { id: 'plasma_wizard', egg: 'plasma_wizard', short: '플라즈마', name: '플라즈마 마법사', text: '느린 마법구로 적을 5초 동안 기절시켜요.', cost: [[['v/diamond', 4]]] },
  { id: 'tanker_turret', egg: 'tanker_turret', short: '탱커', name: '탱커 터렛', text: '좀비를 끌어모아 대신 맞아요.', cost: [[['v/iron_block', 1]]] },
  { id: 'lightning_wizard', egg: 'lightning_wizard', short: '번개', name: '번개 마법사', text: '번개로 기절시키고 폭풍을 불러요.', cost: [[['v/amethyst_block', 1]]] },
  { id: 'iron_golem_turret', egg: 'iron_golem_turret', short: '철골렘', name: '철골렘 터렛', text: '수호 철골렘을 불러 앞에서 싸우게 해요.', cost: [[['v/iron_block', 2]]] },
  { id: 'snow_golem_turret', egg: 'snow_golem_turret', short: '눈골렘', name: '눈골렘 터렛', text: '수호 눈골렘을 불러 멀리서 견제해요.', cost: [[['v/snow_block', 4], ['v/carved_pumpkin', 1]], [['v/emerald', 8]]] },
];
const TOKEN_ROWS = [['turret', '주민'], ['trident', '삼지창'], ['tanker', '탱커'], ['healer', '치유 토템'], ['lightning', '번개'], ['plasma', '플라즈마'], ['bee', '벌 소환사'], ['iron_golem', '철골렘'], ['snow_golem', '눈골렘']];
const GRADES = ['low', 'mid', 'high'], GRADE_KO = { low: '하급', mid: '중급', high: '상급' };
for (const [k, n] of TOKEN_ROWS) for (const g of GRADES) NAMES[`i/${k}_point_token_${g}`] = `${n} 토큰 (${GRADE_KO[g]})`;
const BARTER = [
  ['v/emerald', 1, 'v/iron', 4], ['v/emerald', 1, 'v/gold', 1], ['v/emerald', 4, 'v/diamond', 1], ['v/emerald', 1, 'v/amethyst_block', 1], ['v/emerald', 1, 'v/cobblestone', 16], ['v/emerald', 1, 'v/planks', 16],
  ['v/xp_bottle', 4, 'v/emerald', 1], ['v/rotten_flesh', 32, 'v/emerald', 1], ['v/emerald_block', 9, 'i/condensed_emerald', 1], ['i/condensed_emerald', 1, 'v/emerald_block', 9],
];

// ── 업그레이드 ──
const L = 'low', M = 'mid', H = 'high', Fe = 'v/iron', Au = 'v/gold', Em = 'v/emerald';
const n2 = v => String(Math.round(v * 100) / 100);
// n: [이름, 아이콘, 이름, 설명, 한도(0은 한도 없음), 값 만드는 함수, 내는 것들, 더 있는 조건]
const up = (id, icon, name, text, max, val, pay, x = {}) => ({ id, icon, name, text, max, val, pay: typeof pay == 'function' ? pay : () => pay, ...x });
// 주민 터렛의 토큰 값: 1개부터 한 단계마다 하나씩 늘고, 9개는 중급 하나, 27개는 상급 하나로 바뀐다
const grow = l => { const n = 1 + l; if (n < 27) { const a = []; if (n >= 9) a.push([M, Math.floor(n / 9)]); if (n % 9) a.push([L, n % 9]); return [a]; } const a = [[H, Math.floor(n / 27)]]; if (Math.floor(n % 27 / 9)) a.push([M, Math.floor(n % 27 / 9)]); return [a]; };
const lv = l => '강화 ' + l, one = (a, b) => [[a], [b]];
const once = (on = '배움', off = '안 배움') => l => l ? on : off;

const TREES = {
  villager_turret: { token: 'turret', hp: 55, base: [10, 1], lv: 9, xp: [6, 9], groups: [
    ['기본 강화', [
      up('recharge', 'reload', '재장전', '다음 화살까지 걸리는 시간이 줄어요.', 10, l => n2(3 - l * .25) + '초', grow, { at: 4 }), up('speed', 'speed', '화살 속도', '화살이 더 빠르고 멀리 날아가요.', 15, lv, grow, { at: 3 }),
      up('damage', 'damage', '공격력', '화살 피해가 1 늘어요.', 0, l => '피해 ' + (2 + l), grow, { at: 5 }), up('health', 'health', '최대 체력', '최대 체력이 5 늘어요.', 0, l => '추가 체력 ' + l * 5, grow, { at: 1 }),
      up('invuln', 'invuln', '피격 무적', '맞은 뒤 무적 시간이 1초 늘어요.', 0, l => '추가 ' + l + '초', grow), up('heal', 'regen', '자가 회복', '5초마다 1 회복하고, 레벨업 때 크게 회복해요.', 0, l => '레벨업 때 ' + l * 20 + '%', grow, { at: 1 }),
      up('automation', 'automation', '자동화', '레벨업 때 능력치가 무작위로 함께 올라요.', 0, lv, grow), up('xp_discount', 'xp', '속성 훈련', '레벨업에 필요한 경험치가 절반이 돼요.', 0, (l, s) => '필요 경험치 ' + Math.max(1, Math.ceil(s.need / 2 ** l)), one([L, 1], [Fe, 1]), { again: 1 })]],
    ['화살 효과', [
      up('poison', 'poison', '독', '맞은 적을 중독시켜요.', 255, lv, grow, { at: 2 }), up('wither', 'wither', '위더', '맞은 적의 생명을 계속 깎아요.', 255, lv, grow), up('slowness', 'slowness', '감속', '맞은 적이 느려져요. 5단계는 1초 기절.', 5, lv, grow, { at: 5 }), up('weakness', 'weakness', '나약함', '맞은 적의 공격력이 약해져요.', 5, lv, grow)]],
    ['특수 기술', [
      up('arrow_count', 'arrow_count', '화살 개수', '한 번에 쏘는 화살이 1개 늘어요.', 9, l => 1 + l + '개', one([M, 2], [Au, 1]), { at: 2 }), up('vacuum', 'vacuum', '무중력 화살', '화살이 떨어지지 않고 똑바로 날아가요.', 1, once('켜짐', '꺼짐'), l => l ? one([M, 1], [Au, 1]) : one([M, 2], [Au, 1]), { toggle: 1 }),
      up('pass_blocks', 'pass_blocks', '벽 관통', '화살이 벽을 뚫고 지나가요.', 1, once('켜짐', '꺼짐'), l => l ? one([H, 1], [Em, 1]) : one([H, 5], [Em, 1]), { toggle: 1 }), up('see_walls', 'see_walls', '벽 너머 투시', '벽 뒤에 숨은 적도 찾아내요.', 1, once('켜짐', '꺼짐'), l => l ? one([H, 1], [Em, 1]) : one([H, 3], [Em, 1]), { toggle: 1 })]],
    ['사격 방식 (하나만 켜져요)', [
      up('single', 'pattern_single', '단발', '한 발씩 정확하게 쏴요.', 1, once('사용 중', '꺼짐'), one([M, 1], [Au, 1]), { radio: 1 }), up('fan', 'pattern_fan', '부채꼴', '화살을 넓게 퍼뜨려 쏴요.', 1, once('사용 중', '꺼짐'), one([M, 2], [Au, 1]), { radio: 1, at: 1 }),
      up('burst', 'pattern_burst', '점사', '0.1초 간격으로 줄줄이 쏴요.', 1, once('사용 중', '꺼짐'), one([M, 2], [Au, 1]), { radio: 1 }), up('knock', 'knockback', '넉백', '피해는 10분의 1, 대신 계속 밀어내요.', 1, once('사용 중', '꺼짐'), one([M, 3], [Au, 1]), { radio: 1 }),
      up('heavy', 'heavy', '강공격', '모든 화살을 한 번에 꽂아요.', 1, once('사용 중', '꺼짐'), one([M, 4], [Au, 1]), { radio: 1 })]]] },
  trident_turret: { token: 'trident', hp: 40, base: [15, 1], lv: 6, xp: [3, 6], groups: [
    ['기본 강화', [
      up('damage', 'damage', '공격력', '삼지창 한 발이 더 아파져요.', 0, lv, one([L, 1], [Em, 16]), { at: 3 }), up('range', 'range', '사거리', '더 멀리 보고 더 빨리 날아가요.', 0, l => 16 + l * 4 + '블록', one([L, 1], [Em, 12]), { at: 1 }),
      up('recharge', 'reload', '재장전', '다음 투척까지 걸리는 시간이 줄어요.', 0, lv, one([L, 1], [Em, 16]), { at: 1 }), up('count', 'trident_count', '여러 개', '한 번에 던지는 삼지창이 늘어요.', 0, l => 1 + l + '개', l => one([M, Math.min(10, 1 + Math.floor((1 + l) / 2))], [Em, Math.min(64, 20 + l * 4)]), { at: 1 })]],
    ['전설 기술', [up('pierce', 'pierce', '관통', '한 줄로 선 적을 모두 꿰뚫어요.', 10, l => l + '마리', one([H, 1], [Em, 32]), { at: 2 }), up('lightning', 'lightning', '벼락', '맞은 적에게 벼락이 떨어져요.', 1, once(), one([H, 1], [Em, 48]))]],
    ['던지는 방식', [up('focus', 'pattern_focus', '집중', '모두 한 적에게 던져요.', 1, once('사용 중', '꺼짐'), one([L, 1], [Em, 1]), { radio: 1, at: 1 }), up('fan', 'pattern_tri_fan', '부채꼴', '60도로 넓게 퍼뜨려 던져요.', 1, once('사용 중', '꺼짐'), one([L, 1], [Em, 1]), { radio: 1 })]]] },
  tanker_turret: { token: 'tanker', hp: 67, base: [20, 1], lv: 8, xp: [2, 8], groups: [
    ['도발', [up('duration', 'taunt', '도발 시간', '좀비를 붙잡아 두는 시간이 1초 늘어요.', 0, l => 4 + l + '초', one([L, 1], [Em, 16]), { at: 2 }), up('recharge', 'taunt_reload', '재도발', '도발을 다시 쓰는 시간이 0.5초 줄어요.', 10, l => n2(10 - l * .5) + '초', one([L, 1], [Em, 12]), { at: 4 })]],
    ['방어', [up('thorns', 'thorns', '가시', '때린 적에게 내 체력만큼 되돌려 줘요.', 0, l => '체력의 ' + (2 + l) + '%', one([M, 1], [Em, 24]), { at: 1 }), up('reduction', 'reduction', '강철 태세', '도발하는 동안 덜 아파요.', 12, l => '피해 -' + (10 + l * 5) + '%', one([H, 1], [Em, 32]), { at: 3 })]],
    ['체력', [up('hp1', 'health', '체력 보강', '최대 체력이 4 늘어요.', 0, l => '추가 체력 ' + l * 4, [[[Em, 1]]], { at: 3 }), up('hp64', 'golden_heart', '전설의 심장', '최대 체력이 150 늘어요.', 0, l => '추가 체력 ' + l * 150, [[[Em, 64]]])]]] },
  healer_turret: { token: 'healer', hp: 25, base: [10, 20], lv: 4, xp: [11, 23], groups: [
    ['기본 강화', [up('cooldown', 'reload', '쿨타임', '치유를 0.5초 더 자주 해요.', 18, l => n2(10 - l * .5) + '초', one([L, 1], [Fe, 1]), { at: 5 }), up('range', 'range', '범위', '치유가 닿는 거리가 1블록 늘어요.', 0, l => 8 + l + '블록', one([L, 1], [Fe, 1]), { at: 2 }), up('heal_amount', 'heal', '치유량', '한 번에 하트 반 칸을 더 채워요.', 0, l => '하트 ' + n2(3 + l / 2) + '칸', one([M, 1], [Au, 1]), { at: 3 })]],
    ['특수 기술', [up('shield', 'overheal', '보호막', '넘친 치유가 노란 하트로 쌓여요.', 1, once(), one([M, 1], [Au, 1]), { at: 1 }), up('aoe', 'aoe_heal', '광역 치유', '모두를 한꺼번에 치유. 치유량은 절반.', 1, once(), one([H, 1], [Em, 1]), { needLv: 3 }), up('cleanse', 'cleanse', '정화', '독, 위더 같은 나쁜 효과를 지워요.', 1, once(), one([H, 1], [Em, 1]), { needLv: 5 })]]] },
  lightning_wizard: { token: 'lightning', hp: 45, base: [15, 1], lv: 7, xp: [4, 7], groups: [
    ['번개탄', [up('stun', 'stun', '기절 시간', '맞은 적이 0.5초 더 기절해요.', 0, l => n2(2 + l * .5) + '초', one([L, 1], [Fe, 1]), { at: 2 }), up('charge', 'charge', '빠른 충전', '맞힐 때마다 궁극기가 더 빨리 차요.', 0, l => '-' + (3 + l) + '초', one([L, 1], [Fe, 1]), { at: 3 })]],
    ['번개 폭풍', [up('ult_damage', 'storm', '폭풍 피해', '번개 한 줄기가 더 아파져요.', 0, l => '피해 ' + n2(5 + l * 2.5), one([M, 1], [Au, 1]), { at: 1 }), up('ult_time', 'storm_time', '폭풍 시간', '폭풍이 1초 더 이어져요.', 7, l => 3 + l + '초', one([H, 1], [Em, 1]), { at: 1 }), up('ult_range', 'storm_range', '폭풍 범위', '폭풍이 1블록 더 넓어져요.', 6, l => '반경 ' + (4 + l), one([H, 1], [Em, 1]))]]] },
  plasma_wizard: { token: 'plasma', hp: 30, base: [20, 20], lv: 3, xp: [9, 22], groups: [
    ['마법구', [up('cooldown', 'reload', '쿨타임', '마법구를 0.1초 더 빨리 쏴요.', 15, l => n2(2.5 - l * .1) + '초', one([L, 1], [Fe, 1]), { at: 3 }), up('size', 'orb_size', '크기', '마법구가 25% 커져요.', 5, l => n2(1 + l * .25) + '배', one([L, 1], [Fe, 1]), { at: 2 }), up('damage', 'orb_power', '피해', '마법구 피해가 1.5 늘어요.', 10, l => '피해 ' + n2(5 + l * 1.5), one([M, 1], [Au, 1]), { at: 1 }), up('stun', 'stun', '기절 시간', '맞은 적이 1초 더 기절해요.', 5, l => 5 + l + '초', one([M, 1], [Au, 1]))]],
    ['비기', [up('split', 'orb_split', '갈래 발사', '마법구를 부채꼴로 함께 쏴요.', 2, l => 1 + l + '갈래', one([H, 1], [Em, 1]), { needLv: 4 })]]] },
  bee_summoner_turret: { token: 'bee', hp: 40, base: [15, 1], lv: 6, xp: [1, 6], groups: [
    ['벌', [up('dmg', 'sting', '공격', '벌침이 더 아파져요.', 0, l => '공격 ' + n2(2 + l * 1.5), one([L, 1], [Fe, 1]), { at: 2 }), up('hp', 'bee_health', '체력', '벌의 체력이 2 늘어요.', 0, l => '추가 체력 ' + l * 2, one([L, 1], [Fe, 1]), { at: 1 }), up('life', 'lifetime', '수명', '벌이 5초 더 오래 싸워요.', 0, l => 15 + l * 5 + '초', one([L, 1], [Fe, 1])), up('max', 'bee_count', '마릿수', '함께 부를 수 있는 벌이 늘어요.', 14, l => 1 + l + '마리', one([M, 1], [Au, 1]), { at: 2 })]],
    ['벌집', [up('range', 'range', '탐색 범위', '터렛과 벌이 4블록 더 멀리 봐요.', 0, l => 16 + l * 4 + '블록', one([L, 1], [Fe, 1]), { at: 1 }), up('cooldown', 'summon_time', '소환 주기', '벌을 5초 더 자주 불러요.', 4, l => 30 - l * 5 + '초', one([L, 1], [Fe, 1]), { at: 1 })]],
    ['독침', [up('slow', 'slowness', '감속', '쏘인 적이 느려져요.', 10, lv, one([M, 1], [Au, 1])), up('weak', 'weakness', '나약함', '쏘인 적의 공격력이 약해져요.', 10, lv, one([M, 1], [Au, 1])), up('poison', 'poison', '독', '쏘인 적을 중독시켜요.', 10, lv, one([H, 1], [Em, 1]), { at: 1 }), up('wither', 'wither', '위더', '쏘인 적의 생명을 계속 깎아요.', 10, lv, one([H, 1], [Em, 1]))]]] },
};
// 골렘 터렛: 단계마다 칸이 하나씩이고, 루트는 둘 중 하나만 고를 수 있다
const golemPay = l => [one([L, 1], [Em, 8]), one([L, 2], [Em, 16]), one([M, 1], [Em, 24]), one([M, 2], [Em, 40]), one([H, 1], [Em, 64])][l];
const line = (id, name, kind, icons, texts, at = 0) => ({ id, name, kind, icons, texts, at });
Object.assign(TREES, {
  iron_golem_turret: { token: 'iron_golem', hp: 50, base: [20, 1], lv: 7, xp: [5, 7], lines: [
    line('shield', '방패 루트', 'route', ['health', 'invuln', 'thorns', 'weight', 'giant_guard'], ['체력 +30', '저항 I: 받는 피해가 줄어요.', '받은 근접 피해의 30%를 되돌려 줘요.', '체력 +50, 밀려나지 않아요.', '수호 거인: 체력 +60, 저항 II, 주변 좀비를 도발해요.'], 1),
    line('summon', '소환', 'summon', Array(5).fill('summon_iron'), ['80초마다 소환, 60초 동안 싸워요.', '70초마다 소환, 75초 동안 싸워요.', '60초마다 소환, 동시에 2마리, 90초 동안.', '50초마다 소환, 120초 동안 싸워요.', '40초마다 소환, 동시에 3마리, 사라지지 않아요.'], 3),
    line('destroy', '파괴 루트', 'route', ['damage', 'flame', 'knockback', 'slam', 'giant_break'], ['공격력 +30%', '때린 적에게 불이 붙어요.', '더 멀리 밀쳐내요.', '공격력 +25%, 5초마다 지면 강타 (반경 3)', '파괴 거인: 공격력 +25%, 3초마다 지면 강타 (반경 4)']),
    line('enchant', '인챈트', 'enchant', ['damage', 'flame', 'knockback', 'reduction', 'enchant_all'], ['날카로움: 피해 +2', '화염: 때린 적에게 불이 붙어요.', '밀치기: 넉백 +0.5', '보호: 받는 피해 -20%', '피해 +4, 받는 피해 -30%, 마법부여 빛'], 2)] },
  snow_golem_turret: { token: 'snow_golem', hp: 40, base: [20, 1], lv: 5, xp: [2, 5], lines: [
    line('potion', '물약 루트', 'route', ['potion', 'potion_weak', 'throw_speed', 'potion_wither', 'potion_rage'], ['눈덩이 대신 독과 감속 물약을 던져요.', '나약함 물약도 던져요.', '던지는 속도 +15%', '더 센 물약과 위더를 던져요.', '분노의 물약으로 좀비끼리 싸우게 하고 구름을 남겨요.']),
    line('summon', '소환', 'summon', Array(5).fill('summon_snow'), ['40초마다 소환, 60초 동안 싸워요.', '30초마다 소환, 동시에 2마리.', '25초마다 소환, 동시에 3마리, 90초 동안.', '20초마다 소환해요.', '15초마다 소환, 동시에 4마리, 사라지지 않아요.'], 2),
    line('frost', '서리 루트', 'route', ['frost', 'throw_speed', 'freeze', 'pierce', 'blizzard'], ['맞은 적이 느려져요.', '발사 속도 +20%', '20% 확률로 잠깐 얼려요.', '눈덩이가 적 2마리를 관통해요.', '눈보라: 5초마다 주변을 느리게 하고 동상 피해를 줘요.']),
    line('enchant', '인챈트', 'enchant', ['damage', 'flame', 'knockback', 'reduction', 'enchant_all'], ['날카로움: 피해 +1', '화염: 불붙는 눈덩이', '밀치기: 넉백 +0.3', '보호: 받는 피해 -20%', '피해 +2, 받는 피해 -30%, 마법부여 빛'], 1),
    line('speed', '이동 속도', 'common', Array(5).fill('move_speed'), ['이동 속도 +15%', '이동 속도 +30%', '이동 속도 +45%', '이동 속도 +60%', '이동 속도 +80%, 맞으면 잠깐 빨라져요.'], 2),
    line('firerate', '발사 속도', 'common', Array(5).fill('throw_speed'), ['발사 간격 -10%', '발사 간격 -20%', '발사 간격 -30%', '발사 간격 -40%', '발사 간격 -50%, 25% 확률로 두 발'], 1),
    line('knockback', '넉백', 'common', Array(5).fill('knockback'), ['약하게 밀쳐요.', '보통으로 밀쳐요.', '세게 밀쳐요.', '아주 세게 밀쳐요.', '맞은 적이 살짝 떠올라요. 보스는 절반만.']),
    line('health', '체력', 'common', Array(5).fill('health'), ['체력 +6', '체력 +12', '체력 +20', '체력 +30', '체력 +45'], 1)] },
});
