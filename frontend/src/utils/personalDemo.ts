declare const __FOREST_PERSONAL_DEMO__: boolean;

export const personalDemo = typeof __FOREST_PERSONAL_DEMO__ !== 'undefined' && __FOREST_PERSONAL_DEMO__ === true;
export const personalPlaces = [
  { name: '광교산 산림욕장', message: '광교산 산림욕장이라는 이름의 등록된 숲 목록을 보여주세요.' },
  { name: '노적봉공원', message: '노적봉공원이라는 이름의 등록된 숲 목록을 보여주세요.' },
  { name: '칠보산', message: '칠보산이라는 이름의 등록된 숲 목록을 보여주세요.' },
] as const;
export const defaultPersonalPlace = personalPlaces[2];

// UI memory lasts until a full page reload; the server claim remains authoritative.
export const personalScreenState: { place: (typeof personalPlaces)[number]; attempted: boolean } = {
  place: defaultPersonalPlace, attempted: false,
};
