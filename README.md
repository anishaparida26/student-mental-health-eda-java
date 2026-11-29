# Student Mental Health Analysis — Java

Java implementation of the original Student Mental Health EDA project.

## Dataset
Download `MentalHealthSurvey.csv` from the original repository and place it in this project folder:
https://github.com/Suhanipatra123/student-mental-health-eda

The source dataset contains student demographic, academic, lifestyle and mental-health survey fields, including academic pressure, depression, anxiety, isolation, sports engagement and total score.

## Requirements
- Java 17 or later
- Maven 3.8+

## Run
From this folder:

```bash
mvn clean compile
mvn exec:java -Dexec.args="MentalHealthSurvey.csv"
```

## Outputs
- `cleaned_student_mental_health.csv`
- `depression_by_academic_year.png`
- `anxiety_by_sports_engagement.png`
- `total_score_distribution.png`

## Java libraries
- Apache Commons CSV — CSV loading
- XChart — charts and visualizations
- Java Collections / Streams — cleaning, grouping and descriptive statistics

## Analysis included
- Dataset loading and structure inspection
- Missing-value check
- Duplicate-row removal
- Descriptive statistics (count, mean, min, median, max)
- Average depression by academic year
- Average anxiety by sports engagement
- Pearson correlation for academic pressure vs depression and anxiety vs depression
- PNG visualizations and cleaned CSV export

This is a descriptive educational analysis, not a clinical diagnosis.
