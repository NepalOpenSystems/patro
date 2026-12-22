export interface Holiday {
  readonly ne: string;
  readonly en: string;
}

/** The only year whose holidays are known. */
const YEAR = 2083;

const HOLIDAYS = new Map<string, Holiday>();

/** `month` is 1 to 12 here, as holidays are usually written. */
function add(month: number, day: number, ne: string, en: string): void {
  HOLIDAYS.set(`${month}-${day}`, { ne, en });
}

add(1, 1, "नयाँ वर्ष २०८३", "Nepali New Year");
add(1, 18, "बुद्ध जयन्ती, मजदुर दिवस", "Buddha Jayanti, Labour Day");
add(2, 15, "गणतन्त्र दिवस", "Republic Day");
add(5, 12, "रक्षाबन्धन", "Raksha Bandhan");
add(5, 19, "कृष्ण जन्माष्टमी", "Krishna Janmashtami");
add(6, 3, "संविधान दिवस", "Constitution Day");
add(6, 25, "घटस्थापना", "Ghatasthapana");
add(6, 31, "दशैं बिदा", "Dashain holiday");
add(7, 29, "छठ पर्व", "Chhath");
add(9, 9, "उधौली, योमरी पुन्हि", "Udhauli, Yomari Punhi");
add(9, 10, "क्रिसमस", "Christmas Day");
add(9, 15, "तमु ल्होसार", "Tamu Lhosar");
add(9, 27, "पृथ्वी जयन्ती", "Prithvi Jayanti");
add(10, 1, "माघे संक्रान्ति", "Maghe Sankranti");
add(10, 16, "शहीद दिवस", "Martyrs’ Day");
add(10, 24, "सोनाम ल्होसार", "Sonam Lhosar");
add(11, 7, "प्रजातन्त्र दिवस", "Democracy Day");
add(11, 22, "महाशिवरात्रि", "Maha Shivaratri");
add(11, 24, "महिला दिवस", "Women’s Day");
add(11, 25, "ग्याल्पो ल्होसार", "Gyalpo Lhosar");
add(12, 7, "फागु पूर्णिमा (पहाड)", "Fagu Purnima (hills)");
add(12, 8, "फागु पूर्णिमा (तराई)", "Fagu Purnima (Terai)");
for (let day = 1; day <= 6; day++) add(7, day, "दशैं बिदा", "Dashain holiday");
for (let day = 22; day <= 26; day++) add(7, day, "तिहार बिदा", "Tihar holiday");

/** The public holiday for everyone on a BS date, `month` 0 to 11. */
export function holidayOn(year: number, month: number, day: number): Holiday | null {
  return year === YEAR ? (HOLIDAYS.get(`${month + 1}-${day}`) ?? null) : null;
}
