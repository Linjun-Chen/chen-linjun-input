-- Keep metadata in a shadow candidate so librime still learns the genuine phrase.
local M = {}
local public = { phrase = true, table = true, completion = true, idiom = true }

function M.func(input, env)
    local ctx = env.engine.context
    local private = ctx:get_option("_suishen_private")
    local explain = not ctx:get_option("_suishen_hide_origin")
    local input_code = ctx.input
    for cand in input:iter() do
        local origin
        if explain then
            local genuine = cand:get_genuine()
            local kind = genuine.type
            if cand.type == "suishen_reviewed_initials" or cand.type == "suishen_exact_catalog" then
                origin = "dictionary"
            elseif kind == "user_phrase" or kind == "user_table" then
                local phrase = genuine:to_phrase()
                local count = phrase and phrase.entry.commit_count or 0
                if not private then origin = "user:" .. math.max(0, count) end
            elseif kind == "sentence" or kind == "suishen_inline_mixed" then
                origin = "sentence"
            elseif kind == "user_entry" then
                origin = "phrase"
            elseif public[kind] then
                origin = "dictionary"
            end
        end
        local comment = cand.comment
        local reading = comment:match("^［([a-z' ]+)］$") or comment:match("^%[([a-z' ]+)%]$")
        if reading and reading:gsub("[' ]", "") == input_code:sub(cand.start + 1, cand._end):gsub("[' ]", "") then
            comment = ""
        end
        if origin or comment ~= cand.comment then
            yield(ShadowCandidate(cand, cand.type, cand.text, comment .. "\31" .. (origin or "")))
        else
            yield(cand)
        end
    end
end

return M
