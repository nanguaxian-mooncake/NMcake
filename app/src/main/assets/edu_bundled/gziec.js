// 广州涉外经济职业技术学院(gziec.edu.cn) 拾光课程表适配脚本
// 基于正方教务 v9 接口适配（教学管理信息服务平台，根路径部署，不带 /jwglxt）
// 教务系统：https://jwsoft.gziec.edu.cn/xtgl/login_slogin.html
// 教务支持本地账号密码登录；在应用内登录教务后直接导入即可。

/**
 * 教务系统基础地址（正方 v9，部署在根路径）
 */
const BASE_URL = "https://jwsoft.gziec.edu.cn";

/**
 * 学校作息时间表（教务作息接口无数据时使用）
 * 上午 1-2 节 08:25-10:05、3-4 节 10:20-12:00；下午 5-6 节 14:30-16:10、7-8 节 16:20-18:00（2018 新生指南）
 * 晚上 9-10 节暂无公开作息，按常见安排回退，可在应用内「上课时间」中调整
 */
const FALLBACK_TIME_SLOTS = [
    { number: 1, startTime: "08:25", endTime: "09:10" },
    { number: 2, startTime: "09:20", endTime: "10:05" },
    { number: 3, startTime: "10:20", endTime: "11:05" },
    { number: 4, startTime: "11:15", endTime: "12:00" },
    { number: 5, startTime: "14:30", endTime: "15:15" },
    { number: 6, startTime: "15:25", endTime: "16:10" },
    { number: 7, startTime: "16:20", endTime: "17:05" },
    { number: 8, startTime: "17:15", endTime: "18:00" },
    { number: 9, startTime: "19:00", endTime: "19:45" },
    { number: 10, startTime: "19:55", endTime: "20:40" }
];

/**
 * 教务页面可能改写 Array.prototype.filter / String.prototype.trim 等原生方法，
 * 这里统一用不依赖被改写方法的方式处理字符串与数组。
 */
function safeTrim(value) {
    return String(value == null ? '' : value).replace(/^\s+|\s+$/g, '');
}

/**
 * 合并连续节次、完全重复记录，并合并同节次的周次
 */
function mergeAndDistinctCourses(courses) {
    if (!Array.isArray(courses) || courses.length <= 1) return courses;

    const list = courses.map(c => ({
        ...c,
        name: c.name || '',
        teacher: c.teacher || '',
        position: c.position || '',
        weeks: Array.isArray(c.weeks) ? [...c.weeks].sort((a, b) => a - b) : []
    }));

    list.sort((a, b) => {
        return a.name.localeCompare(b.name) ||
            a.teacher.localeCompare(b.teacher) ||
            a.position.localeCompare(b.position) ||
            (a.day || 0) - (b.day || 0) ||
            a.weeks.join(',').localeCompare(b.weeks.join(',')) ||
            (a.startSection || 0) - (b.startSection || 0);
    });

    const step1Merged = [];
    let current = list[0];

    for (let i = 1; i < list.length; i++) {
        const next = list[i];
        const isSameCourseAndWeeks =
            current.name === next.name &&
            current.teacher === next.teacher &&
            current.position === next.position &&
            current.day === next.day &&
            current.weeks.join(',') === next.weeks.join(',');

        const isContinuous = current.endSection + 1 === next.startSection;
        const isDuplicate = current.startSection === next.startSection && current.endSection === next.endSection;

        if (isSameCourseAndWeeks && isContinuous) {
            current.endSection = next.endSection;
        } else if (isSameCourseAndWeeks && isDuplicate) {
            continue;
        } else {
            step1Merged.push(current);
            current = next;
        }
    }
    step1Merged.push(current);

    step1Merged.sort((a, b) => {
        return a.name.localeCompare(b.name) ||
            a.teacher.localeCompare(b.teacher) ||
            a.position.localeCompare(b.position) ||
            (a.day || 0) - (b.day || 0) ||
            (a.startSection || 0) - (b.startSection || 0) ||
            (a.endSection || 0) - (b.endSection || 0);
    });

    const step2Merged = [];
    let cur = step1Merged[0];

    for (let i = 1; i < step1Merged.length; i++) {
        const nxt = step1Merged[i];
        const isSameCourseAndSection =
            cur.name === nxt.name &&
            cur.teacher === nxt.teacher &&
            cur.position === nxt.position &&
            cur.day === nxt.day &&
            cur.startSection === nxt.startSection &&
            cur.endSection === nxt.endSection;

        if (isSameCourseAndSection) {
            cur.weeks = Array.from(new Set([...cur.weeks, ...nxt.weeks])).sort((a, b) => a - b);
        } else {
            step2Merged.push(cur);
            cur = nxt;
        }
    }
    step2Merged.push(cur);

    return step2Merged;
}

/**
 * 解析周次字符串，处理单双周和多段周次，如 "5-7周(单),8-18周"
 */
function parseWeeks(weekStr) {
    if (!weekStr) return [];

    const cleaned = String(weekStr)
        .replace(/周数[:：]/g, '')
        .replace(/第/g, '')
        .replace(/周/g, '')
        .replace(/共\s*\d+\s*.*$/g, '');

    const segments = cleaned.split(/[,，、;；]/);
    const weeks = [];
    const segRegex = /(\d+)(?:\s*[-~]\s*(\d+))?\s*(?:[（(]?\s*([单双])\s*周?\s*[)）]?)?/g;

    for (const seg of segments) {
        const s = safeTrim(seg);
        if (!s) continue;
        segRegex.lastIndex = 0;
        let m;
        while ((m = segRegex.exec(s)) !== null) {
            if (m[0] === '') {
                segRegex.lastIndex++;
                continue;
            }
            const start = parseInt(m[1], 10);
            const end = m[2] ? parseInt(m[2], 10) : start;
            const flagStr = m[3] || '';
            let flag = 0;
            if (flagStr.includes('单')) flag = 1;
            else if (flagStr.includes('双')) flag = 2;

            for (let w = start; w <= end; w++) {
                if (flag === 1 && w % 2 === 0) continue;
                if (flag === 2 && w % 2 !== 0) continue;
                weeks.push(w);
            }
        }
    }

    return [...new Set(weeks)].sort((a, b) => a - b);
}

/**
 * 解析节次字符串，如 "1-2"、"3,4"、"9-10"
 */
function parseSections(jcs) {
    const text = String(jcs || '').replace(/节/g, '');
    const matches = text.match(/\d+/g) || [];
    const nums = [];
    for (let i = 0; i < matches.length; i++) {
        const value = Number(matches[i]);
        if (!Number.isNaN(value) && value > 0) nums.push(value);
    }
    if (nums.length === 0) return [];
    let start = nums[0];
    let end = nums[0];
    for (let i = 1; i < nums.length; i++) {
        if (nums[i] < start) start = nums[i];
        if (nums[i] > end) end = nums[i];
    }
    return [start, end];
}

/**
 * 解析课表接口返回的 JSON 数据
 */
function parseJsonData(jsonData) {
    if (!jsonData || !Array.isArray(jsonData.kbList)) {
        return [];
    }

    const initialCourseList = [];
    for (const rawCourse of jsonData.kbList) {
        if (!rawCourse.kcmc || !rawCourse.xqj || !rawCourse.jcs || !rawCourse.zcd) {
            continue;
        }
        const weeksArray = parseWeeks(rawCourse.zcd);
        if (weeksArray.length === 0) continue;

        const sections = parseSections(rawCourse.jcs);
        const day = Number(rawCourse.xqj);
        if (sections.length !== 2 || isNaN(day) || day < 1 || day > 7) continue;

        initialCourseList.push({
            name: safeTrim(rawCourse.kcmc),
            teacher: safeTrim(rawCourse.xm || ''),
            position: safeTrim(rawCourse.cdmc || ''),
            day: day,
            startSection: sections[0],
            endSection: sections[1],
            weeks: weeksArray
        });
    }

    return mergeAndDistinctCourses(initialCourseList);
}

/**
 * 教务「消息总览」里的调课/停课提醒（正方 v9 审批流消息）
 * 接口：POST {BASE_URL}/xtgl/index_cxDbsy.html?doType=query（只读查询）
 * 待阅(sfyy=1)与已阅(sfyy=2)都要查；分页参数为 queryModel.currentPage / queryModel.pageSize。
 */
const NOTICE_QUERY_URL = `${BASE_URL}/xtgl/index_cxDbsy.html?doType=query`;
const NOTICE_PAGE_SIZE = 100;
const NOTICE_MAX_PAGES = 10;
const NOTICE_DAY_CHARS = "一二三四五六日天";
const NOTICE_CHANGE_RE = /^调课提醒[:：]\s*(.+?)老师于第(\d+)(?:\s*[-~～]\s*(\d+))?周星期([一二三四五六日天])第(\d+)(?:\s*[-~～]\s*(\d+))?节在(.+?)上的(.+?)课程调课到由(.+?)老师在第(\d+)(?:\s*[-~～]\s*(\d+))?周星期([一二三四五六日天])第(\d+)(?:\s*[-~～]\s*(\d+))?节(.*?)上课/;
const NOTICE_CANCEL_RE = /^停课提醒[:：]\s*原定(.+?)老师在第(\d+)(?:\s*[-~～]\s*(\d+))?周星期([一二三四五六日天])第(\d+)(?:\s*[-~～]\s*(\d+))?节于(.+?)上的(.+?)课程停上/;

function noticeWeekRange(startText, endText) {
    const start = parseInt(startText, 10);
    const end = endText ? parseInt(endText, 10) : start;
    if (isNaN(start) || isNaN(end) || start < 1 || end < start) return [];
    const weeks = [];
    for (let w = start; w <= end; w++) weeks.push(w);
    return weeks;
}

function noticeSectionRange(startText, endText) {
    const start = parseInt(startText, 10);
    const end = endText ? parseInt(endText, 10) : start;
    if (isNaN(start) || isNaN(end) || start < 1 || end < start) return [];
    const sections = [];
    for (let s = start; s <= end; s++) sections.push(s);
    return sections;
}

function noticeDayNumber(char) {
    return NOTICE_DAY_CHARS.indexOf(char) % 7 + 1;
}

/**
 * 解析一条提醒原文；无法识别返回 null（调用方只提示、不改课表）
 */
function parseScheduleNotice(text) {
    const raw = safeTrim(text);
    let match = raw.match(NOTICE_CHANGE_RE);
    if (match) {
        const weeks = noticeWeekRange(match[2], match[3]);
        const sections = noticeSectionRange(match[5], match[6]);
        const newWeeks = noticeWeekRange(match[10], match[11]);
        const newSections = noticeSectionRange(match[13], match[14]);
        if (weeks.length > 0 && sections.length > 0 && newWeeks.length > 0 && newSections.length > 0) {
            return {
                kind: "move",
                text: raw,
                teacher: safeTrim(match[1]),
                weeks: weeks,
                day: noticeDayNumber(match[4]),
                startSection: sections[0],
                endSection: sections[sections.length - 1],
                room: safeTrim(match[7]),
                course: safeTrim(match[8]),
                newTeacher: safeTrim(match[9]),
                newWeeks: newWeeks,
                newDay: noticeDayNumber(match[12]),
                newStartSection: newSections[0],
                newEndSection: newSections[newSections.length - 1],
                newRoom: safeTrim(match[15])
            };
        }
    }
    match = raw.match(NOTICE_CANCEL_RE);
    if (match) {
        const weeks = noticeWeekRange(match[2], match[3]);
        const sections = noticeSectionRange(match[5], match[6]);
        if (weeks.length > 0 && sections.length > 0) {
            return {
                kind: "cancel",
                text: raw,
                teacher: safeTrim(match[1]),
                weeks: weeks,
                day: noticeDayNumber(match[4]),
                startSection: sections[0],
                endSection: sections[sections.length - 1],
                room: safeTrim(match[7]),
                course: safeTrim(match[8])
            };
        }
    }
    return null;
}

function parseNoticeDateMs(text) {
    const match = /^(\d{4})-(\d{1,2})-(\d{1,2})/.exec(safeTrim(text));
    if (!match) return null;
    return Date.UTC(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
}

async function fetchNoticePage(sfyy, page) {
    const body = `flag=1&sfyy=${sfyy}&queryModel.currentPage=${page}&queryModel.pageSize=${NOTICE_PAGE_SIZE}`;
    const response = await fetch(NOTICE_QUERY_URL, {
        method: "POST",
        headers: {
            "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
            "x-requested-with": "XMLHttpRequest",
            "Accept": "application/json, text/javascript, */*; q=0.01"
        },
        body: body,
        credentials: "include"
    });
    if (!response.ok) return null;
    const json = await response.json();
    if (!json || !Array.isArray(json.items)) return null;
    return json;
}

/**
 * 拉取待阅与已阅两栏的全部提醒；只取正文与时间，不保存姓名/学号等字段
 */
async function fetchScheduleNotices() {
    const seen = {};
    const notices = [];
    for (let pass = 0; pass < 2; pass++) {
        const sfyy = pass === 0 ? 1 : 2;
        let fetched = 0;
        for (let page = 1; page <= NOTICE_MAX_PAGES; page++) {
            let json = null;
            try {
                json = await fetchNoticePage(sfyy, page);
            } catch (e) {
                json = null;
            }
            if (!json) break;
            const items = json.items;
            if (items.length === 0) break;
            let added = 0;
            for (let i = 0; i < items.length; i++) {
                const item = items[i] || {};
                const text = safeTrim(item.xxnr || item.xxbt || "");
                if (!text) continue;
                const time = safeTrim(item.cjsj || "");
                const id = safeTrim(item.zjxx || item.id || "") || (time + "|" + text);
                if (seen[id]) continue;
                seen[id] = true;
                notices.push({ id: id, time: time, text: text });
                added++;
            }
            fetched += items.length;
            const total = Number(json.totalResult);
            const echoedPage = Number(json.currentPage);
            if (added === 0) break;
            if (total > 0 && fetched >= total) break;
            if (echoedPage > 0 && echoedPage !== page) break;
        }
    }
    return notices;
}

function courseHasAllWeeks(course, weeks) {
    for (let i = 0; i < weeks.length; i++) {
        if (course.weeks.indexOf(weeks[i]) === -1) return false;
    }
    return true;
}

function removeCourseWeeks(course, weeks) {
    const kept = [];
    for (let i = 0; i < course.weeks.length; i++) {
        if (weeks.indexOf(course.weeks[i]) === -1) kept.push(course.weeks[i]);
    }
    course.weeks = kept;
}

function dropEmptyCourses(courses) {
    for (let i = courses.length - 1; i >= 0; i--) {
        if (!courses[i].weeks || courses[i].weeks.length === 0) courses.splice(i, 1);
    }
}

function matchNoticeCourses(courses, notice) {
    const exact = [];
    const byName = [];
    const byTeacher = [];
    for (let i = 0; i < courses.length; i++) {
        const course = courses[i];
        if (course.day !== notice.day) continue;
        if (course.startSection !== notice.startSection || course.endSection !== notice.endSection) continue;
        if (!courseHasAllWeeks(course, notice.weeks)) continue;
        const sameName = course.name === notice.course;
        const sameTeacher = course.teacher === notice.teacher;
        if (sameName && sameTeacher) exact.push(course);
        else if (sameName) byName.push(course);
        else if (sameTeacher) byTeacher.push(course);
    }
    if (exact.length === 1) return exact;
    if (exact.length > 1) {
        const sameRoom = [];
        for (let i = 0; i < exact.length; i++) {
            if (exact[i].position === notice.room) sameRoom.push(exact[i]);
        }
        return sameRoom.length === 1 ? sameRoom : [];
    }
    if (byName.length === 1) return byName;
    if (byTeacher.length === 1) return byTeacher;
    return [];
}

function mergeWeeksSorted(a, b) {
    const merged = [];
    for (let i = 0; i < a.length; i++) merged.push(a[i]);
    for (let i = 0; i < b.length; i++) {
        if (merged.indexOf(b[i]) === -1) merged.push(b[i]);
    }
    merged.sort((x, y) => x - y);
    return merged;
}

function applyMoveNotice(courses, notice) {
    const matched = matchNoticeCourses(courses, notice);
    if (matched.length === 0) return false;
    const primary = matched[0];
    const name = primary.name;
    const teacher = notice.newTeacher || primary.teacher;
    const room = notice.newRoom || primary.position;
    for (let i = 0; i < matched.length; i++) removeCourseWeeks(matched[i], notice.weeks);
    dropEmptyCourses(courses);
    let existing = null;
    for (let i = 0; i < courses.length; i++) {
        const course = courses[i];
        if (course.name === name && course.teacher === teacher && course.position === room &&
            course.day === notice.newDay &&
            course.startSection === notice.newStartSection && course.endSection === notice.newEndSection) {
            existing = course;
            break;
        }
    }
    if (existing) {
        existing.weeks = mergeWeeksSorted(existing.weeks, notice.newWeeks);
        if (!existing.remark) existing.remark = notice.text;
    } else {
        const newWeeks = [];
        for (let i = 0; i < notice.newWeeks.length; i++) newWeeks.push(notice.newWeeks[i]);
        courses.push({
            name: name,
            teacher: teacher,
            position: room,
            day: notice.newDay,
            startSection: notice.newStartSection,
            endSection: notice.newEndSection,
            weeks: newWeeks,
            remark: notice.text
        });
    }
    return true;
}

function applyCancelNotice(courses, notice) {
    const matched = matchNoticeCourses(courses, notice);
    if (matched.length === 0) return false;
    for (let i = 0; i < matched.length; i++) removeCourseWeeks(matched[i], notice.weeks);
    dropEmptyCourses(courses);
    return true;
}

/**
 * 把本学期提醒按发布时间顺序应用到课程列表。
 * 只应用发布时间落在本学期附近、且周次在学期范围内的提醒；解析不了或匹配不到只计数，不改课表。
 */
async function applyScheduleNotices(courses, calendar, totalWeeks) {
    const summary = { fetched: 0, applied: 0, skipped: 0 };
    const startMs = parseNoticeDateMs(calendar && calendar.startDate);
    if (startMs === null || !(totalWeeks > 0)) return summary;
    const earliestMs = startMs - 45 * 86400000;
    const latestMs = startMs + (totalWeeks * 7 - 1 + 14) * 86400000;
    const notices = await fetchScheduleNotices();
    summary.fetched = notices.length;
    notices.sort((a, b) => (a.time < b.time ? -1 : (a.time > b.time ? 1 : 0)));
    for (let i = 0; i < notices.length; i++) {
        const notice = notices[i];
        const timeMs = parseNoticeDateMs(notice.time);
        if (timeMs === null || timeMs < earliestMs || timeMs > latestMs) continue;
        const parsed = parseScheduleNotice(notice.text);
        if (!parsed) {
            summary.skipped++;
            continue;
        }
        let inTerm = true;
        for (let w = 0; w < parsed.weeks.length; w++) {
            if (parsed.weeks[w] < 1 || parsed.weeks[w] > totalWeeks) inTerm = false;
        }
        if (parsed.kind === "move") {
            for (let w = 0; w < parsed.newWeeks.length; w++) {
                if (parsed.newWeeks[w] < 1 || parsed.newWeeks[w] > totalWeeks) inTerm = false;
            }
        }
        if (!inTerm) continue;
        const applied = parsed.kind === "move" ? applyMoveNotice(courses, parsed) : applyCancelNotice(courses, parsed);
        if (applied) summary.applied++;
        else summary.skipped++;
    }
    return summary;
}

async function promptUserToStart() {
    return await window.shiguangBridgePromise.showAlert(
        "广州涉外经济职业技术学院课表导入",
        "导入前请确保您已登录教务系统（jwsoft.gziec.edu.cn），并保持登录状态",
        "好的，开始导入"
    );
}

/**
 * 从课表页读取学年学期选项（学年取选中项前后各 2 年，共 5 个）
 */
async function fetchAcademicOptions() {
    const url = `${BASE_URL}/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151`;

    try {
        const response = await fetch(url, {
            method: "GET",
            credentials: "include"
        });
        if (!response.ok) return null;

        const htmlText = await response.text();
        const parser = new DOMParser();
        const doc = parser.parseFromString(htmlText, "text/html");

        const allYearOptions = [];
        const yearNodes = doc.querySelectorAll("#xnm option");
        for (let i = 0; i < yearNodes.length; i++) {
            const opt = yearNodes[i];
            if (opt.value === "") continue;
            allYearOptions.push({
                value: opt.value,
                text: safeTrim(opt.textContent),
                selected: opt.selected
            });
        }

        const semesterOptions = [];
        const semesterNodes = doc.querySelectorAll("#xqm option");
        for (let i = 0; i < semesterNodes.length; i++) {
            const opt = semesterNodes[i];
            if (opt.value === "") continue;
            semesterOptions.push({
                value: opt.value,
                text: safeTrim(opt.textContent),
                selected: opt.selected
            });
        }

        if (allYearOptions.length === 0 || semesterOptions.length === 0) {
            return null;
        }

        const selectedIndex = allYearOptions.findIndex(opt => opt.selected);
        const defaultSemesterIndex = semesterOptions.findIndex(opt => opt.selected);

        if (selectedIndex === -1) {
            return {
                yearOptions: allYearOptions.slice(0, 5),
                semesterOptions,
                defaultYearIndex: 0,
                defaultSemesterIndex: defaultSemesterIndex !== -1 ? defaultSemesterIndex : 0
            };
        }

        const start = Math.max(0, selectedIndex - 2);
        const end = Math.min(allYearOptions.length, selectedIndex + 3);
        return {
            yearOptions: allYearOptions.slice(start, end),
            defaultYearIndex: selectedIndex - start,
            semesterOptions,
            defaultSemesterIndex: defaultSemesterIndex !== -1 ? defaultSemesterIndex : 0
        };
    } catch (e) {
        return null;
    }
}

/**
 * 提示用户选择学年和学期
 */
async function selectAcademicYearAndSemester() {
    const optionsData = await fetchAcademicOptions();
    if (!optionsData) {
        window.shiguangBridge.showToast("从教务系统读取学年学期失败，请确保已登录教务系统。");
        return null;
    }

    const { yearOptions, semesterOptions, defaultYearIndex, defaultSemesterIndex } = optionsData;

    const yearIndex = await window.shiguangBridgePromise.showSingleSelection(
        "选择学年",
        JSON.stringify(yearOptions.map(item => item.text)),
        defaultYearIndex
    );
    if (yearIndex === null || yearIndex === -1) return null;
    const selectedYearCode = yearOptions[yearIndex].value;

    const semesterIndex = await window.shiguangBridgePromise.showSingleSelection(
        "选择学期",
        JSON.stringify(semesterOptions.map(item => item.text)),
        defaultSemesterIndex
    );
    if (semesterIndex === null || semesterIndex === -1) return null;
    const selectedSemesterCode = semesterOptions[semesterIndex].value;

    return {
        academicYear: selectedYearCode,
        semesterCode: selectedSemesterCode
    };
}

/**
 * 获取学期开学日期与总周数（校历）
 */
async function fetchSemesterCalendar(academicYear, semesterCode) {
    const url = `${BASE_URL}/kbcx/xskbcxZccx_cxZcByXnxq.html?gnmkdm=N2154`;
    const requestBody = `xnm=${academicYear}&xqm=${semesterCode}`;

    try {
        const response = await fetch(url, {
            method: "POST",
            headers: {
                "accept": "application/json, text/javascript, */*; q=0.01",
                "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
                "x-requested-with": "XMLHttpRequest"
            },
            body: requestBody,
            credentials: "include"
        });
        if (!response.ok) return { startDate: null, weekCount: null };

        const json = await response.json();
        if (!Array.isArray(json) || json.length === 0) {
            return { startDate: null, weekCount: null };
        }

        const firstWeekObj = json.find(item => String(item.zs) === "1" || String(item.zsmc) === "1") || json[0];
        let startDate = null;
        if (firstWeekObj.rq) {
            const startDateStr = String(firstWeekObj.rq).split('/')[0];
            if (/^\d{4}-\d{2}-\d{2}$/.test(startDateStr)) startDate = startDateStr;
        }
        if (!startDate && firstWeekObj.zcrq) {
            const match = String(firstWeekObj.zcrq).match(/(\d{4}-\d{2}-\d{2})/);
            if (match) startDate = match[1];
        }
        if (!startDate && firstWeekObj.ksrq) {
            const match = String(firstWeekObj.ksrq).match(/(\d{4}-\d{2}-\d{2})/);
            if (match) startDate = match[1];
        }
        return { startDate: startDate, weekCount: json.length };
    } catch (e) {
        return { startDate: null, weekCount: null };
    }
}

/**
 * 把教务返回的节次时间数组转成作息列表
 */
function parseTimeSlots(json) {
    if (!Array.isArray(json) || json.length === 0) return null;
    const seen = {};
    const timeSlots = [];
    for (const item of json) {
        if (!item || !item.jcmc || !item.qssj || !item.jssj) continue;
        const num = Number(item.jcmc);
        if (isNaN(num) || num < 1 || seen[num]) continue;
        const start = String(item.qssj).substring(0, 5);
        const end = String(item.jssj).substring(0, 5);
        if (!/^\d{2}:\d{2}$/.test(start) || !/^\d{2}:\d{2}$/.test(end)) continue;
        seen[num] = true;
        timeSlots.push({ number: num, startTime: start, endTime: end });
    }
    timeSlots.sort((a, b) => a.number - b.number);
    return timeSlots.length > 0 ? timeSlots : null;
}

/**
 * 尝试从教务获取作息时间表；学校未配置时返回 null，使用内置作息
 */
async function fetchTimeSlots(academicYear, semesterCode) {
    const candidates = [
        { url: `${BASE_URL}/kbcx/xskbcx_cxRjc.html?gnmkdm=N2151`, body: `xnm=${academicYear}&xqm=${semesterCode}` },
        { url: `${BASE_URL}/jzgl/skxxMobile_cxRsdjc.html?gnmkdm=N2154`, body: `xnm=${academicYear}&xqm=${semesterCode}&xqh_id=1` }
    ];
    for (const candidate of candidates) {
        try {
            const response = await fetch(candidate.url, {
                method: "POST",
                headers: {
                    "accept": "application/json, text/javascript, */*; q=0.01",
                    "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
                    "x-requested-with": "XMLHttpRequest"
                },
                body: candidate.body,
                credentials: "include"
            });
            if (!response.ok) continue;
            const slots = parseTimeSlots(await response.json());
            if (slots) return slots;
        } catch (e) {
            // 单个接口不可用时继续尝试下一个
        }
    }
    return null;
}

/**
 * 请求并解析课程数据
 */
async function fetchAndParseCourses(academicYear, semesterCode) {
    const requestBody = `xnm=${academicYear}&xqm=${semesterCode}&kzlx=ck&xsdm=&kclbdm=`;
    const targetUrl = `${BASE_URL}/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151`;

    const [courseResponse, calendar, fetchedTimeSlots] = await Promise.all([
        fetch(targetUrl, {
            method: "POST",
            headers: {
                "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
                "x-requested-with": "XMLHttpRequest"
            },
            body: requestBody,
            credentials: "include"
        }),
        fetchSemesterCalendar(academicYear, semesterCode),
        fetchTimeSlots(academicYear, semesterCode)
    ]);

    try {
        if (courseResponse.ok) {
            const jsonText = await courseResponse.text();
            const jsonData = JSON.parse(jsonText);
            if (jsonData && jsonData.kbList) {
                const parsedCourses = parseJsonData(jsonData);
                if (parsedCourses.length > 0) {
                    const maxWeek = parsedCourses.reduce((max, c) => Math.max(max, c.weeks[c.weeks.length - 1] || 0), 0);
                    const totalWeeks = calendar.weekCount && calendar.weekCount > 0
                        ? calendar.weekCount
                        : Math.max(1, maxWeek);
                    const safeTotalWeeks = Math.min(60, totalWeeks);
                    let noticeSummary = { fetched: 0, applied: 0, skipped: 0 };
                    try {
                        noticeSummary = await applyScheduleNotices(parsedCourses, calendar, safeTotalWeeks);
                    } catch (e) {
                        // 调课提醒读取异常不影响原始课表导入
                        noticeSummary = { fetched: 0, applied: 0, skipped: 0 };
                    }
                    return {
                        courses: parsedCourses,
                        noticeSummary: noticeSummary,
                        config: {
                            semesterStartDate: calendar.startDate,
                            semesterTotalWeeks: safeTotalWeeks,
                            defaultClassDuration: 45,
                            defaultBreakDuration: 10,
                            firstDayOfWeek: 1
                        },
                        timeSlots: fetchedTimeSlots
                    };
                }
            }
        }
    } catch (e) {
        // 解析失败按无数据处理
    }

    window.shiguangBridge.showToast("未能获取课表数据，请检查网络环境或登录状态。");
    return null;
}

async function saveCourses(parsedCourses) {
    try {
        await window.shiguangBridgePromise.saveImportedCourses(JSON.stringify(parsedCourses));
        return true;
    } catch (error) {
        window.shiguangBridge.showToast(`课程保存失败: ${error.message}`);
        return false;
    }
}

async function importPresetTimeSlots(timeSlots) {
    const finalTimeSlots = timeSlots && timeSlots.length > 0 ? timeSlots : FALLBACK_TIME_SLOTS;
    try {
        await window.shiguangBridgePromise.savePresetTimeSlots(JSON.stringify(finalTimeSlots));
    } catch (error) {
        window.shiguangBridge.showToast("导入时间段失败: " + error.message);
    }
}

async function runImportFlow() {
    const alertConfirmed = await promptUserToStart();
    if (!alertConfirmed) {
        window.shiguangBridge.showToast("用户取消了导入。");
        return;
    }

    const selection = await selectAcademicYearAndSemester();
    if (!selection) {
        window.shiguangBridge.showToast("未选择学年学期，导入流程终止。");
        return;
    }

    const { academicYear, semesterCode } = selection;
    const result = await fetchAndParseCourses(academicYear, semesterCode);
    if (result === null) {
        return;
    }

    const { courses, config, timeSlots } = result;
    const noticeSummary = result.noticeSummary || { fetched: 0, applied: 0, skipped: 0 };

    await importPresetTimeSlots(timeSlots);

    try {
        await window.shiguangBridgePromise.saveCourseConfig(JSON.stringify(config));
    } catch (error) {
        window.shiguangBridge.showToast(`课表配置保存失败: ${error.message}`);
    }

    const saveResult = await saveCourses(courses);
    if (!saveResult) {
        return;
    }

    let successMessage = `课程导入成功，共导入 ${courses.length} 门课程！`;
    if (noticeSummary.applied > 0) {
        successMessage = `课程导入成功，共导入 ${courses.length} 门课程，已应用 ${noticeSummary.applied} 条调课/停课提醒！`;
    }
    if (noticeSummary.skipped > 0) {
        successMessage += `另有 ${noticeSummary.skipped} 条教务提醒需到教务核对。`;
    }
    window.shiguangBridge.showToast(successMessage);
    window.shiguangBridge.notifyTaskCompletion();
}

runImportFlow();
