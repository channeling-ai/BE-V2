-- AI 컨텍스트 인사이트 카드1의 2순위 폴백(콘텐츠 효율 진단)을 위한 신규 SuggestionType 추가.
-- channel_suggestion.type CHECK 제약에 CONTENT_EFFICIENCY 허용값 추가 (AI_CONTEXT_INSIGHT_SPEC.md 참고).

ALTER TABLE channel_suggestion
    DROP CONSTRAINT channel_suggestion_type_check;

ALTER TABLE channel_suggestion
    ADD CONSTRAINT channel_suggestion_type_check
        CHECK ((type)::text = ANY
               ((ARRAY ['VIRAL_VIDEO'::character varying,
                        'CONTENT_EFFICIENCY'::character varying,
                        'GENERAL_GROWTH'::character varying,
                        'TREND_KEYWORD'::character varying,
                        'COMMENT_SENTIMENT'::character varying])::text[]));
