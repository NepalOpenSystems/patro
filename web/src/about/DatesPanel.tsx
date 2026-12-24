import { LAST_OFFICIAL_YEAR } from "../calendar/calendar.ts";
import { number } from "../calendar/names.ts";
import { giveFeedback } from "../feedback/feedback.ts";
import { language, text } from "../state.ts";
import "./dates.css";

/** How far the dates can be trusted, and where they can differ. */
export function DatesPanel() {
  const year = number(LAST_OFFICIAL_YEAR, language.value);
  const items: [title: string, words: string][] = [
    [
      text("मिति", "Dates"),
      text(
        `${year} सालपछिका मिति अनुमान हुन्। आधिकारिक पात्रो आएपछि महिना एक दिन घटीबढी हुन सक्छ।`,
        `Years after ${year} BS are forecasts. A month can turn out a day longer or shorter once the official patro is out.`,
      ),
    ],
    [
      text("तिथि", "Tithi"),
      text(
        "काठमाडौंको सूर्योदयमा चलिरहेको तिथि देखाइन्छ। सूर्योदयतिर तिथि फेरिँदा अर्को पात्रोमा एक दिन फरक देखिन सक्छ।",
        "Each day shows the tithi at sunrise in Kathmandu. When it changes close to sunrise, another patro can be a day apart.",
      ),
    ],
    [
      text("चाडपर्व र बिदा", "Festivals and holidays"),
      text(
        `अहिले ${year} सालका बिदा मात्र छन्। इद र कुनै ठाउँ वा समुदायका बिदा नहुन सक्छन्। सरकारले बिदा थप्न वा सार्न पनि सक्छ।`,
        `Only ${year} BS is in so far. Eid, and holidays for one area or community, may be missing. The government can also add or move a day.`,
      ),
    ],
    [
      text("सूर्य र चन्द्रमा", "Sun and moon"),
      text(
        "समथर, खुला ठाउँका लागि हिसाब गरिएको समय हो। डाँडाले गर्दा ढिलो वा चाँडो देखिन सक्छ।",
        "Times are worked out for flat, open land. Hills can make them look earlier or later.",
      ),
    ],
  ];
  return (
    <div class="dates">
      <p class="dates-lead">
        {text(
          "पात्रो स्वयंसेवकले बनाएको हो, सरकारी होइन। पूजाआजा, कानुनी काम वा अरू महत्त्वपूर्ण कुराका लागि आधिकारिक पात्रो पनि हेर्नुहोस्।",
          "Patro is made by volunteers, not the government. For a puja, legal work or anything else that matters, check the official patro too.",
        )}
      </p>
      <div class="dates-card">
        {items.map(([title, words]) => (
          <section key={title}>
            <h3>{title}</h3>
            <p>{words}</p>
          </section>
        ))}
      </div>
      <button type="button" class="main-button wide-button press" onClick={() => giveFeedback("date")}>
        {text("मिलेन? हामीलाई भन्नुहोस्", "Looks wrong? Tell us")}
      </button>
    </div>
  );
}
