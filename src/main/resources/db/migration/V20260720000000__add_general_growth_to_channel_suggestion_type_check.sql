-- AI 컨텍스트 인사이트 카드1 폴백(역주행 후보 없을 때 일반 성장 분석)을 위한 신규 SuggestionType 추가.
-- channel_suggestion.type CHECK 제약에 GENERAL_GROWTH 허용값 추가 (AI_CONTEXT_INSIGHT_SPEC.md 참고).

ALTER TABLE channel_suggestion
    DROP CONSTRAINT channel_suggestion_type_check;

ALTER TABLE channel_suggestion
    ADD CONSTRAINT channel_suggestion_type_check
        CHECK ((type)::text = ANY
               ((ARRAY ['VIRAL_VIDEO'::character varying,
                        'GENERAL_GROWTH'::character varying,
                        'TREND_KEYWORD'::character varying,
                        'COMMENT_SENTIMENT'::character varying])::text[]));
