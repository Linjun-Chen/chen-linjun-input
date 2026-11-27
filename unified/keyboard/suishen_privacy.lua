local M = {}

function M.func(input, env)
    local private = env.engine.context:get_option("_suishen_private")
    for cand in input:iter() do
        if private then
            -- A literal candidate has no word-dictionary entry for librime to persist.
            local literal = Candidate("private", cand.start, cand._end, cand.text, cand.comment)
            literal.preedit = cand.preedit
            literal.quality = cand.quality
            yield(literal)
        else
            yield(cand)
        end
    end
end

return M
