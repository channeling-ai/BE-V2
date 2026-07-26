-- 추천/체험 리포트도 개요 화면에 요약을 함께 내려주기 위한 컬럼.
-- 일반 리포트(report.overview_summary)와 같은 {title, content, tag} 구조.
-- seo/analysis 요약은 추천 리포트에 입력(seo 점수·이탈 데이터)이 없어 만들지 않는다.
ALTER TABLE recommend_report
    ADD COLUMN overview_summary_json JSONB;
