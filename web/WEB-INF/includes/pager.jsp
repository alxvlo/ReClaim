<%-- Needs ${pg} (a Page) and ${base} (path plus filters, ending in ? or &). The including page declares the c taglib. --%>
<c:if test="${pg.pages > 1}">
    <c:set var="pgTail" value="&sort=${param.sort}&dir=${param.dir}"/>
    <nav aria-label="Pages">
        <ul class="pagination flex-wrap">
            <li class="page-item ${pg.hasPrev ? '' : 'disabled'}">
                <a class="page-link" rel="prev" href="<c:out value='${base}page=${pg.page - 1}${pgTail}'/>">Previous</a>
            </li>
            <c:forEach var="n" items="${pg.pageNumbers}">
                <c:choose>
                    <c:when test="${n == 0}"><li class="page-item disabled"><span class="page-link">&hellip;</span></li></c:when>
                    <c:otherwise>
                        <li class="page-item ${n == pg.page ? 'active' : ''}">
                            <a class="page-link" href="<c:out value='${base}page=${n}${pgTail}'/>" ${n == pg.page ? 'aria-current="page"' : ''}>${n}</a>
                        </li>
                    </c:otherwise>
                </c:choose>
            </c:forEach>
            <li class="page-item ${pg.hasNext ? '' : 'disabled'}">
                <a class="page-link" rel="next" href="<c:out value='${base}page=${pg.page + 1}${pgTail}'/>">Next</a>
            </li>
        </ul>
    </nav>
</c:if>
<p class="text-muted small">${pg.total} result${pg.total == 1 ? '' : 's'}</p>
